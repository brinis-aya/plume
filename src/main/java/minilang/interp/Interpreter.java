package minilang.interp;

import minilang.LangError;
import minilang.ast.Expr;
import minilang.ast.Stmt;
import minilang.lexer.TokenType;
import minilang.semantique.SymbolTable;

import java.io.PrintStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Exécution par parcours de l'AST (pattern Visitor). Valeurs : Long (entier), Boolean (booleen), String (texte).
 * Suppose un programme déjà validé par le TypeChecker.
 */
public final class Interpreter implements Expr.Visitor<Object>, Stmt.Visitor<Void> {

    /** Remonte la pile Java jusqu'à l'appel de fonction lors d'un 'retour'. */
    private static final class ReturnSignal extends RuntimeException {
        final Object value;

        ReturnSignal(Object value) {
            super(null, null, false, false);
            this.value = value;
        }
    }

    private final PrintStream out;
    private final Map<String, Stmt.Function> functions = new HashMap<>();
    private SymbolTable<Object> env = new SymbolTable<>();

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
        env.assign(s.name, evaluate(s.value));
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
        while ((Boolean) evaluate(s.cond)) s.body.accept(this);
        return null;
    }

    @Override
    public Void visitBlock(Stmt.Block s) {
        env.enter();
        try {
            for (Stmt st : s.stmts) st.accept(this);
        } finally {
            env.exit(); // aussi quand un 'retour' traverse le bloc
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
        return switch (e.op) {
            case NON -> !(Boolean) v;
            default -> arith(e.line, e.col, () -> Math.negateExact((Long) v));
        };
    }

    @Override
    public Object visitBinary(Expr.Binary e) {
        // opérateurs logiques paresseux
        if (e.op == TokenType.ET) return (Boolean) evaluate(e.left) && (Boolean) evaluate(e.right);
        if (e.op == TokenType.OU) return (Boolean) evaluate(e.left) || (Boolean) evaluate(e.right);

        Object l = evaluate(e.left), r = evaluate(e.right);
        return switch (e.op) {
            case PLUS -> (l instanceof String || r instanceof String)
                    ? str(l) + str(r)
                    : arith(e.opLine, e.opCol, () -> Math.addExact((Long) l, (Long) r));
            case MOINS -> arith(e.opLine, e.opCol, () -> Math.subtractExact((Long) l, (Long) r));
            case ETOILE -> arith(e.opLine, e.opCol, () -> Math.multiplyExact((Long) l, (Long) r));
            case SLASH -> {
                nonZero(r, e);
                yield arith(e.opLine, e.opCol, () -> Math.divideExact((Long) l, (Long) r));
            }
            case MODULO -> {
                nonZero(r, e);
                yield (Long) l % (Long) r;
            }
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
        Stmt.Function f = functions.get(e.name);
        Object[] args = e.args.stream().map(this::evaluate).toArray();
        SymbolTable<Object> saved = env;
        env = new SymbolTable<>(saved.globals()); // nouvelle portée locale, globales partagées
        env.enter();
        for (int i = 0; i < args.length; i++) env.declare(f.params.get(i).name(), args[i]);
        try {
            f.body.accept(this);
            return null;
        } catch (ReturnSignal r) {
            return r.value;
        } catch (StackOverflowError so) {
            throw new LangError("récursion trop profonde dans '" + e.name + "'", e.line, e.col);
        } finally {
            env = saved;
        }
    }

    // ---------- outils ----------

    private static void nonZero(Object r, Expr.Binary e) {
        if ((Long) r == 0L) throw new LangError("division par zéro", e.opLine, e.opCol);
    }

    private interface LongOp { long apply(); }

    private static Long arith(int line, int col, LongOp op) {
        try {
            return op.apply();
        } catch (ArithmeticException ex) {
            throw new LangError("dépassement de capacité entière", line, col);
        }
    }
}
