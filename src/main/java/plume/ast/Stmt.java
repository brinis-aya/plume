package plume.ast;

import java.util.List;

/** Nœud d'instruction de l'AST. Chaque sous-classe accepte un {@link Visitor}. */
public abstract class Stmt {
    public final int line, col;

    protected Stmt(int line, int col) {
        this.line = line;
        this.col = col;
    }

    public abstract <R> R accept(Visitor<R> v);

    public interface Visitor<R> {
        R visitVarDecl(VarDecl s);
        R visitAssign(Assign s);
        R visitIf(If s);
        R visitWhile(While s);
        R visitBreak(Break s);
        R visitBlock(Block s);
        R visitPrint(Print s);
        R visitReturn(Return s);
        R visitExprStmt(ExprStmt s);
        R visitFunction(Function s);
    }

    /** var nom: type = init; */
    public static final class VarDecl extends Stmt {
        public final String name;
        public final Type type;
        public final Expr init;

        public VarDecl(String name, Type type, Expr init, int line, int col) {
            super(line, col);
            this.name = name;
            this.type = type;
            this.init = init;
        }

        public <R> R accept(Visitor<R> v) { return v.visitVarDecl(this); }
    }

    /** cible = valeur; la cible est une {@link Expr.Variable} ou un {@link Expr.Index}. */
    public static final class Assign extends Stmt {
        public final Expr target;
        public final Expr value;

        public Assign(Expr target, Expr value) {
            super(target.line, target.col);
            this.target = target;
            this.value = value;
        }

        public <R> R accept(Visitor<R> v) { return v.visitAssign(this); }
    }

    /** si (cond) then [sinon otherwise] ; otherwise peut être null. */
    public static final class If extends Stmt {
        public final Expr cond;
        public final Stmt then;
        public final Stmt otherwise;

        public If(Expr cond, Stmt then, Stmt otherwise, int line, int col) {
            super(line, col);
            this.cond = cond;
            this.then = then;
            this.otherwise = otherwise;
        }

        public <R> R accept(Visitor<R> v) { return v.visitIf(this); }
    }

    /** tantque (cond) body. La boucle 'pour' est traduite en tantque par le parser. */
    public static final class While extends Stmt {
        public final Expr cond;
        public final Stmt body;

        public While(Expr cond, Stmt body, int line, int col) {
            super(line, col);
            this.cond = cond;
            this.body = body;
        }

        public <R> R accept(Visitor<R> v) { return v.visitWhile(this); }
    }

    /** sortir; : quitte la boucle la plus interne. */
    public static final class Break extends Stmt {
        public Break(int line, int col) { super(line, col); }

        public <R> R accept(Visitor<R> v) { return v.visitBreak(this); }
    }

    /** { ... } : ouvre une nouvelle portée. */
    public static final class Block extends Stmt {
        public final List<Stmt> stmts;

        public Block(List<Stmt> stmts, int line, int col) {
            super(line, col);
            this.stmts = List.copyOf(stmts);
        }

        public <R> R accept(Visitor<R> v) { return v.visitBlock(this); }
    }

    public static final class Print extends Stmt {
        public final Expr expr;

        public Print(Expr expr, int line, int col) {
            super(line, col);
            this.expr = expr;
        }

        public <R> R accept(Visitor<R> v) { return v.visitPrint(this); }
    }

    /** retour [valeur]; value peut être null. */
    public static final class Return extends Stmt {
        public final Expr value;

        public Return(Expr value, int line, int col) {
            super(line, col);
            this.value = value;
        }

        public <R> R accept(Visitor<R> v) { return v.visitReturn(this); }
    }

    public static final class ExprStmt extends Stmt {
        public final Expr expr;

        public ExprStmt(Expr expr) {
            super(expr.line, expr.col);
            this.expr = expr;
        }

        public <R> R accept(Visitor<R> v) { return v.visitExprStmt(this); }
    }

    public static final class Function extends Stmt {
        public record Param(String name, Type type, int line, int col) { }

        public final String name;
        public final List<Param> params;
        public final Type returnType;
        public final Block body;

        public Function(String name, List<Param> params, Type returnType, Block body, int line, int col) {
            super(line, col);
            this.name = name;
            this.params = List.copyOf(params);
            this.returnType = returnType;
            this.body = body;
        }

        public <R> R accept(Visitor<R> v) { return v.visitFunction(this); }
    }
}
