package plume.vm;

import plume.interp.Builtins;
import plume.ast.Expr;
import plume.ast.Stmt;
import plume.semantique.TypeChecker;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static plume.vm.OpCode.*;

/**
 * Compilation de l'AST vérifié en bytecode (encore un Visitor).
 * Les noms sont résolus ici, une fois pour toutes : chaque variable devient un numéro de case
 * (locale dans le cadre de la fonction, ou globale), il n'y a plus de recherche par nom à l'exécution.
 * Les structures de contrôle deviennent des sauts, avec « backpatching » des adresses inconnues.
 */
public final class Compiler implements Expr.Visitor<Void>, Stmt.Visitor<Void> {

    private final Map<String, Integer> functionIndex = new HashMap<>();
    private final List<FunctionProto> functions = new ArrayList<>();
    private final Map<String, Integer> globals = new HashMap<>();

    // état de la fonction en cours de compilation
    private FunctionProto fn;
    private Deque<Map<String, Integer>> scopes = new ArrayDeque<>(); // vide = niveau global du programme
    private int nextSlot;
    private Deque<List<Integer>> breakJumps = new ArrayDeque<>();

    public Bytecode compile(List<Stmt> program) {
        for (Stmt s : program) {
            if (s instanceof Stmt.Function f) {
                functionIndex.put(f.name, functions.size());
                functions.add(new FunctionProto(f.name, f.params.size()));
            }
        }
        FunctionProto main = new FunctionProto("<principal>", 0);
        fn = main;
        for (Stmt s : program) s.accept(this);
        emit(RETURN_VOID, 0, 0);
        return new Bytecode(main, List.copyOf(functions), globals.size());
    }

    private int emit(OpCode op, int line, int col, int... operands) {
        return fn.chunk.emit(op, line, col, operands);
    }

    private int constant(Object v) { return fn.chunk.addConstant(v); }

    // ---------- variables ----------

    /** Déclare une variable : globale au niveau du programme, sinon case locale du cadre courant. */
    private void declareAndStore(String name, int line, int col) {
        if (scopes.isEmpty()) {
            int g = globals.size();
            globals.put(name, g);
            emit(STORE_GLOBAL, line, col, g);
        } else {
            int slot = nextSlot++;
            fn.nLocals = Math.max(fn.nLocals, nextSlot);
            scopes.peek().put(name, slot);
            emit(STORE_LOCAL, line, col, slot);
        }
    }

    private void load(String name, int line, int col) {
        for (Map<String, Integer> scope : scopes) { // de la portée la plus interne vers l'extérieur
            Integer slot = scope.get(name);
            if (slot != null) {
                emit(LOAD_LOCAL, line, col, slot);
                return;
            }
        }
        emit(LOAD_GLOBAL, line, col, globals.get(name));
    }

    private void store(String name, int line, int col) {
        for (Map<String, Integer> scope : scopes) {
            Integer slot = scope.get(name);
            if (slot != null) {
                emit(STORE_LOCAL, line, col, slot);
                return;
            }
        }
        emit(STORE_GLOBAL, line, col, globals.get(name));
    }

    // ---------- instructions ----------

    @Override
    public Void visitFunction(Stmt.Function f) {
        FunctionProto savedFn = fn;
        Deque<Map<String, Integer>> savedScopes = scopes;
        int savedSlot = nextSlot;
        Deque<List<Integer>> savedBreaks = breakJumps;

        fn = functions.get(functionIndex.get(f.name));
        scopes = new ArrayDeque<>();
        scopes.push(new HashMap<>());
        breakJumps = new ArrayDeque<>();
        nextSlot = 0;
        for (Stmt.Function.Param p : f.params) scopes.peek().put(p.name(), nextSlot++); // les arguments occupent les premières cases
        f.body.accept(this);
        emit(RETURN_VOID, f.line, f.col);

        fn = savedFn;
        scopes = savedScopes;
        nextSlot = savedSlot;
        breakJumps = savedBreaks;
        return null;
    }

    @Override
    public Void visitVarDecl(Stmt.VarDecl s) {
        s.init.accept(this); // avant la déclaration : 'var x = x' lit la variable extérieure
        declareAndStore(s.name, s.line, s.col);
        return null;
    }

    @Override
    public Void visitAssign(Stmt.Assign s) {
        if (s.target instanceof Expr.Index ix) {
            ix.target.accept(this);
            ix.index.accept(this);
            s.value.accept(this);
            emit(INDEX_SET, ix.opLine, ix.opCol);
        } else {
            s.value.accept(this);
            Expr.Variable v = (Expr.Variable) s.target;
            store(v.name, v.line, v.col);
        }
        return null;
    }

    @Override
    public Void visitIf(Stmt.If s) {
        s.cond.accept(this);
        int toElse = emit(JUMP_IF_FALSE, s.line, s.col, -1);
        s.then.accept(this);
        if (s.otherwise == null) {
            fn.chunk.patchJump(toElse);
        } else {
            int toEnd = emit(JUMP, s.line, s.col, -1);
            fn.chunk.patchJump(toElse);
            s.otherwise.accept(this);
            fn.chunk.patchJump(toEnd);
        }
        return null;
    }

    @Override
    public Void visitWhile(Stmt.While s) {
        int start = fn.chunk.size();
        s.cond.accept(this);
        int exit = emit(JUMP_IF_FALSE, s.line, s.col, -1);
        breakJumps.push(new ArrayList<>());
        s.body.accept(this);
        emit(JUMP, s.line, s.col, start);
        fn.chunk.patchJump(exit);
        for (int jump : breakJumps.pop()) fn.chunk.patchJump(jump);
        return null;
    }

    @Override
    public Void visitBreak(Stmt.Break s) {
        breakJumps.peek().add(emit(JUMP, s.line, s.col, -1)); // adresse connue seulement à la fin de la boucle
        return null;
    }

    @Override
    public Void visitBlock(Stmt.Block s) {
        scopes.push(new HashMap<>());
        for (Stmt st : s.stmts) st.accept(this);
        nextSlot -= scopes.pop().size(); // les cases du bloc sont réutilisables après lui
        return null;
    }

    @Override
    public Void visitPrint(Stmt.Print s) {
        s.expr.accept(this);
        emit(PRINT, s.line, s.col);
        return null;
    }

    @Override
    public Void visitReturn(Stmt.Return s) {
        if (s.value == null) {
            emit(RETURN_VOID, s.line, s.col);
        } else {
            s.value.accept(this);
            emit(RETURN, s.line, s.col);
        }
        return null;
    }

    @Override
    public Void visitExprStmt(Stmt.ExprStmt s) {
        s.expr.accept(this);
        emit(POP, s.line, s.col); // tout appel empile une valeur (null pour une fonction sans retour)
        return null;
    }

    // ---------- expressions ----------

    @Override
    public Void visitLiteral(Expr.Literal e) {
        emit(CONST, e.line, e.col, constant(e.value));
        return null;
    }

    @Override
    public Void visitVariable(Expr.Variable e) {
        load(e.name, e.line, e.col);
        return null;
    }

    @Override
    public Void visitUnary(Expr.Unary e) {
        e.right.accept(this);
        emit(e.op == plume.lexer.TokenType.NON ? NOT : NEG, e.line, e.col);
        return null;
    }

    @Override
    public Void visitBinary(Expr.Binary e) {
        switch (e.op) {
            case ET, OU -> { // court-circuit : la valeur de gauche reste le résultat si elle décide
                e.left.accept(this);
                int jump = emit(e.op == plume.lexer.TokenType.ET ? JUMP_IF_FALSE_KEEP : JUMP_IF_TRUE_KEEP, e.opLine, e.opCol, -1);
                emit(POP, e.opLine, e.opCol);
                e.right.accept(this);
                fn.chunk.patchJump(jump);
            }
            default -> {
                e.left.accept(this);
                e.right.accept(this);
                OpCode op = switch (e.op) {
                    case PLUS -> ADD;
                    case MOINS -> SUB;
                    case ETOILE -> MUL;
                    case SLASH -> DIV;
                    case MODULO -> MOD;
                    case EGAL_EGAL -> EQ;
                    case DIFF -> NE;
                    case INF -> LT;
                    case INF_EGAL -> LE;
                    case SUP -> GT;
                    case SUP_EGAL -> GE;
                    default -> throw new IllegalStateException("opérateur inconnu " + e.op);
                };
                emit(op, e.opLine, e.opCol);
            }
        }
        return null;
    }

    @Override
    public Void visitCall(Expr.Call e) {
        for (Expr a : e.args) a.accept(this);
        int b = Builtins.index(e.name);
        if (e.name.equals(TypeChecker.TAILLE)) emit(LEN, e.line, e.col);
        else if (b >= 0) emit(BUILTIN, e.line, e.col, b);
        else emit(CALL, e.line, e.col, functionIndex.get(e.name));
        return null;
    }

    @Override
    public Void visitIndex(Expr.Index e) {
        e.target.accept(this);
        e.index.accept(this);
        emit(INDEX_GET, e.opLine, e.opCol);
        return null;
    }

    @Override
    public Void visitArrayLit(Expr.ArrayLit e) {
        for (Expr x : e.elements) x.accept(this);
        emit(ARRAY, e.line, e.col, e.elements.size());
        return null;
    }

    @Override
    public Void visitNewArray(Expr.NewArray e) {
        e.size.accept(this);
        emit(NEW_ARRAY, e.line, e.col, constant(e.elementType.defaultValue()));
        return null;
    }
}
