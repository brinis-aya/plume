package plume.interp;

import plume.LangError;
import plume.ast.Expr;
import plume.ast.Stmt;
import plume.lexer.TokenType;
import plume.semantique.SymbolTable;
import plume.semantique.TypeChecker;

import java.io.PrintStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Exécution par parcours de l'AST (pattern Visitor).
 * Valeurs : Long (entier), Boolean (booleen), String (texte), Object[] (tableau, passé par référence).
 * Suppose un programme déjà validé par le TypeChecker.
 * Les erreurs d'exécution sont les mêmes, au même endroit, que celles de la machine virtuelle.
 */
public final class Interpreter implements Expr.Visitor<Object>, Stmt.Visitor<Void> {

    /** Nombre maximal d'appels imbriqués, identique pour les deux moteurs d'exécution. */
    public static final int MAX_APPELS = 10_000;
    /** Taille maximale d'un tableau créé avec 'nouveau'. */
    public static final long MAX_TAILLE = 10_000_000;

    /** Remonte la pile Java jusqu'à l'appel de fonction lors d'un 'retour'. */
    private static final class ReturnSignal extends RuntimeException {
        final Object value;

        ReturnSignal(Object value) {
            super(null, null, false, false);
            this.value = value;
        }
    }

    /** Remonte jusqu'à la boucle lors d'un 'sortir'. */
    private static final class BreakSignal extends RuntimeException {
        static final BreakSignal INSTANCE = new BreakSignal();

        private BreakSignal() { super(null, null, false, false); }
    }

    private final PrintStream out;
    private final Map<String, Stmt.Function> functions = new HashMap<>();
    private SymbolTable<Object> env = new SymbolTable<>();
    private int depth;

    public Interpreter(PrintStream out) {
        this.out = out;
    }

    public void run(List<Stmt> program) {
        for (Stmt s : program) {
            if (s instanceof Stmt.Function f) functions.put(f.name, f);
        }
        for (Stmt s : program) s.accept(this);
    }

    public Object evaluate(Expr e) { return e.accept(this); }

    /** Représentation textuelle d'une valeur, pour afficher et la concaténation. */
    public static String str(Object v) {
        if (v instanceof Boolean b) return b ? "vrai" : "faux";
        if (v instanceof Object[] a) return Arrays.stream(a).map(Interpreter::str).collect(Collectors.joining(", ", "[", "]"));
        return String.valueOf(v);
    }

    // ---------- instructions ----------

    @Override
    public Void visitFunction(Stmt.Function s) { return null; } // déjà enregistrée dans run()

    @Override
    public Void visitVarDecl(Stmt.VarDecl s) {
        env.declare(s.name, evaluate(s.init));
        return null;
    }

    @Override
    public Void visitAssign(Stmt.Assign s) {
        if (s.target instanceof Expr.Index ix) {
            Object[] array = (Object[]) evaluate(ix.target);
            long i = (Long) evaluate(ix.index);
            Object value = evaluate(s.value);
            array[checkIndex(array, i, ix.opLine, ix.opCol)] = value;
        } else {
            env.assign(((Expr.Variable) s.target).name, evaluate(s.value));
        }
        return null;
    }

    @Override
    public Void visitIf(Stmt.If s) {
        if ((Boolean) evaluate(s.cond)) s.then.accept(this);
        else if (s.otherwise != null) s.otherwise.accept(this);
        return null;
    }

    @Override
    public Void visitWhile(Stmt.While s) {
        try {
            while ((Boolean) evaluate(s.cond)) s.body.accept(this);
        } catch (BreakSignal b) {
            // sortie de boucle
        }
        return null;
    }

    @Override
    public Void visitBreak(Stmt.Break s) { throw BreakSignal.INSTANCE; }

    @Override
    public Void visitBlock(Stmt.Block s) {
        env.enter();
        try {
            for (Stmt st : s.stmts) st.accept(this);
        } finally {
            env.exit(); // aussi quand 'retour' ou 'sortir' traverse le bloc
        }
        return null;
    }

    @Override
    public Void visitPrint(Stmt.Print s) {
        out.print(str(evaluate(s.expr)) + "\n"); // "\n" et pas println : même sortie sous Windows et Linux
        return null;
    }

    @Override
    public Void visitReturn(Stmt.Return s) {
        throw new ReturnSignal(s.value == null ? null : evaluate(s.value));
    }

    @Override
    public Void visitExprStmt(Stmt.ExprStmt s) {
        evaluate(s.expr);
        return null;
    }

    // ---------- expressions ----------

    @Override
    public Object visitLiteral(Expr.Literal e) { return e.value; }

    @Override
    public Object visitVariable(Expr.Variable e) { return env.lookup(e.name); }

    @Override
    public Object visitUnary(Expr.Unary e) {
        Object v = evaluate(e.right);
        if (e.op == TokenType.NON) return !(Boolean) v;
        return Ops.neg((Long) v, e.line, e.col);
    }

    @Override
    public Object visitBinary(Expr.Binary e) {
        // opérateurs logiques paresseux
        if (e.op == TokenType.ET) return (Boolean) evaluate(e.left) && (Boolean) evaluate(e.right);
        if (e.op == TokenType.OU) return (Boolean) evaluate(e.left) || (Boolean) evaluate(e.right);

        Object l = evaluate(e.left), r = evaluate(e.right);
        int ln = e.opLine, c = e.opCol;
        return switch (e.op) {
            case PLUS -> Ops.add(l, r, ln, c);
            case MOINS -> Ops.sub((Long) l, (Long) r, ln, c);
            case ETOILE -> Ops.mul((Long) l, (Long) r, ln, c);
            case SLASH -> Ops.div((Long) l, (Long) r, ln, c);
            case MODULO -> Ops.mod((Long) l, (Long) r, ln, c);
            case INF -> (Long) l < (Long) r;
            case INF_EGAL -> (Long) l <= (Long) r;
            case SUP -> (Long) l > (Long) r;
            case SUP_EGAL -> (Long) l >= (Long) r;
            case EGAL_EGAL -> Objects.equals(l, r);
            case DIFF -> !Objects.equals(l, r);
            default -> throw new IllegalStateException("opérateur inconnu " + e.op);
        };
    }

    @Override
    public Object visitCall(Expr.Call e) {
        if (e.name.equals(TypeChecker.TAILLE)) return Ops.taille(evaluate(e.args.get(0)));
        Object[] args = e.args.stream().map(this::evaluate).toArray();
        int b = Builtins.index(e.name);
        if (b >= 0) return Builtins.ALL.get(b).impl().apply(args, e.line, e.col);
        Stmt.Function f = functions.get(e.name);
        if (depth >= MAX_APPELS) throw new LangError("récursion trop profonde dans '" + e.name + "'", e.line, e.col);
        SymbolTable<Object> saved = env;
        env = new SymbolTable<>(saved.globals()); // nouvelle portée locale, globales partagées
        env.enter();
        for (int i = 0; i < args.length; i++) env.declare(f.params.get(i).name(), args[i]);
        depth++;
        try {
            f.body.accept(this);
            return null;
        } catch (ReturnSignal r) {
            return r.value;
        } finally {
            depth--;
            env = saved;
        }
    }

    @Override
    public Object visitIndex(Expr.Index e) {
        Object[] array = (Object[]) evaluate(e.target);
        long i = (Long) evaluate(e.index);
        return array[checkIndex(array, i, e.opLine, e.opCol)];
    }

    @Override
    public Object visitArrayLit(Expr.ArrayLit e) {
        return e.elements.stream().map(this::evaluate).toArray();
    }

    @Override
    public Object visitNewArray(Expr.NewArray e) {
        Object[] array = new Object[Ops.checkSize((Long) evaluate(e.size), e.line, e.col)];
        for (int i = 0; i < array.length; i++) array[i] = e.elementType.defaultValue();
        return array;
    }

    static int checkIndex(Object[] array, long i, int line, int col) {
        return Ops.checkIndex(array.length, i, line, col);
    }
}
