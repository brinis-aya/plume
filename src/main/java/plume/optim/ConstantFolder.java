package plume.optim;

import plume.LangError;
import plume.ast.Expr;
import plume.ast.Stmt;
import plume.interp.Interpreter;

import java.util.List;

/**
 * Optimisation : pliage de constantes et élimination de code mort.
 * 2 * 3 + x devient 6 + x ; si (faux) { ... } disparaît ; tantque (faux) { ... } aussi.
 * Le calcul réutilise l'interpréteur : la sémantique pliée est identique par construction.
 * Les opérations qui échoueraient (division par zéro, dépassement) ne sont pas pliées :
 * l'erreur reste levée à l'exécution, à la bonne ligne.
 */
public final class ConstantFolder implements Expr.Visitor<Expr>, Stmt.Visitor<Stmt> {

    private final Interpreter evaluator = new Interpreter(null);
    private int folded = 0;

    public List<Stmt> fold(List<Stmt> program) {
        return program.stream().map(this::fold).toList();
    }

    /** Nombre de nœuds simplifiés. */
    public int foldedCount() { return folded; }

    private Stmt fold(Stmt s) { return s.accept(this); }

    private Expr fold(Expr e) { return e.accept(this); }

    private List<Expr> foldAll(List<Expr> es) { return es.stream().map(this::fold).toList(); }

    private Expr tryEvaluate(Expr e) {
        try {
            Object v = evaluator.evaluate(e);
            folded++;
            return new Expr.Literal(v, e.line, e.col);
        } catch (LangError err) {
            return e;
        }
    }

    // ---------- expressions ----------

    @Override
    public Expr visitLiteral(Expr.Literal e) { return e; }

    @Override
    public Expr visitVariable(Expr.Variable e) { return e; }

    @Override
    public Expr visitUnary(Expr.Unary e) {
        Expr right = fold(e.right);
        Expr u = new Expr.Unary(e.op, right, e.line, e.col);
        return right instanceof Expr.Literal ? tryEvaluate(u) : u;
    }

    @Override
    public Expr visitBinary(Expr.Binary e) {
        Expr left = fold(e.left), right = fold(e.right);
        Expr b = new Expr.Binary(left, e.op, right, e.opLine, e.opCol);
        return left instanceof Expr.Literal && right instanceof Expr.Literal ? tryEvaluate(b) : b;
    }

    @Override
    public Expr visitCall(Expr.Call e) { return new Expr.Call(e.name, foldAll(e.args), e.line, e.col); }

    @Override
    public Expr visitIndex(Expr.Index e) {
        return new Expr.Index(fold(e.target), fold(e.index), e.opLine, e.opCol);
    }

    @Override
    public Expr visitArrayLit(Expr.ArrayLit e) { return new Expr.ArrayLit(foldAll(e.elements), e.line, e.col); }

    @Override
    public Expr visitNewArray(Expr.NewArray e) {
        return new Expr.NewArray(e.elementType, fold(e.size), e.line, e.col);
    }

    // ---------- instructions ----------

    @Override
    public Stmt visitVarDecl(Stmt.VarDecl s) {
        return new Stmt.VarDecl(s.name, s.type, fold(s.init), s.line, s.col);
    }

    @Override
    public Stmt visitAssign(Stmt.Assign s) { return new Stmt.Assign(fold(s.target), fold(s.value)); }

    @Override
    public Stmt visitIf(Stmt.If s) {
        Expr cond = fold(s.cond);
        Stmt then = fold(s.then);
        Stmt otherwise = s.otherwise == null ? null : fold(s.otherwise);
        if (cond instanceof Expr.Literal lit) { // branche connue à la compilation
            folded++;
            if ((Boolean) lit.value) return then;
            return otherwise != null ? otherwise : empty(s);
        }
        return new Stmt.If(cond, then, otherwise, s.line, s.col);
    }

    @Override
    public Stmt visitWhile(Stmt.While s) {
        Expr cond = fold(s.cond);
        if (cond instanceof Expr.Literal lit && !(Boolean) lit.value) {
            folded++;
            return empty(s);
        }
        return new Stmt.While(cond, fold(s.body), s.line, s.col);
    }

    @Override
    public Stmt visitBreak(Stmt.Break s) { return s; }

    @Override
    public Stmt visitBlock(Stmt.Block s) {
        return new Stmt.Block(s.stmts.stream().map(this::fold).toList(), s.line, s.col);
    }

    @Override
    public Stmt visitPrint(Stmt.Print s) { return new Stmt.Print(fold(s.expr), s.line, s.col); }

    @Override
    public Stmt visitReturn(Stmt.Return s) {
        return new Stmt.Return(s.value == null ? null : fold(s.value), s.line, s.col);
    }

    @Override
    public Stmt visitExprStmt(Stmt.ExprStmt s) { return new Stmt.ExprStmt(fold(s.expr)); }

    @Override
    public Stmt visitFunction(Stmt.Function s) {
        return new Stmt.Function(s.name, s.params, s.returnType, (Stmt.Block) fold(s.body), s.line, s.col);
    }

    private static Stmt empty(Stmt at) { return new Stmt.Block(List.of(), at.line, at.col); }
}
