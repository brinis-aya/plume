package plume.ast;

import plume.lexer.TokenType;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Affiche l'AST : expressions en notation préfixée, ex. (+ 1 (* 2 3)), instructions en arbre indenté.
 * Sert aux tests du parser et à l'option --ast.
 */
public final class AstPrinter implements Expr.Visitor<String>, Stmt.Visitor<Void> {

    private final StringBuilder out = new StringBuilder();
    private int indent;

    public String print(Expr e) { return e.accept(this); }

    public String print(List<Stmt> program) {
        out.setLength(0);
        for (Stmt s : program) s.accept(this);
        return out.toString();
    }

    // ---------- instructions ----------

    private void line(String text) {
        out.append("  ".repeat(indent)).append(text).append('\n');
    }

    private void nested(Stmt s) {
        indent++;
        if (s instanceof Stmt.Block b) b.stmts.forEach(x -> x.accept(this));
        else s.accept(this);
        indent--;
    }

    @Override
    public Void visitFunction(Stmt.Function s) {
        String params = s.params.stream().map(p -> p.name() + ": " + p.type()).collect(Collectors.joining(", "));
        line("fonction " + s.name + "(" + params + ")" + (s.returnType == Type.VIDE ? "" : ": " + s.returnType));
        nested(s.body);
        return null;
    }

    @Override
    public Void visitVarDecl(Stmt.VarDecl s) {
        line("var " + s.name + ": " + s.type + " = " + print(s.init));
        return null;
    }

    @Override
    public Void visitAssign(Stmt.Assign s) {
        line("affecter " + print(s.target) + " = " + print(s.value));
        return null;
    }

    @Override
    public Void visitIf(Stmt.If s) {
        line("si " + print(s.cond));
        nested(s.then);
        if (s.otherwise != null) {
            line("sinon");
            nested(s.otherwise);
        }
        return null;
    }

    @Override
    public Void visitWhile(Stmt.While s) {
        line("tantque " + print(s.cond));
        nested(s.body);
        return null;
    }

    @Override
    public Void visitBreak(Stmt.Break s) {
        line("sortir");
        return null;
    }

    @Override
    public Void visitBlock(Stmt.Block s) {
        line("bloc");
        nested(s);
        return null;
    }

    @Override
    public Void visitPrint(Stmt.Print s) {
        line("afficher " + print(s.expr));
        return null;
    }

    @Override
    public Void visitReturn(Stmt.Return s) {
        line(s.value == null ? "retour" : "retour " + print(s.value));
        return null;
    }

    @Override
    public Void visitExprStmt(Stmt.ExprStmt s) {
        line(print(s.expr));
        return null;
    }

    // ---------- expressions ----------

    @Override
    public String visitLiteral(Expr.Literal e) {
        if (e.value instanceof String s) return "\"" + s + "\"";
        if (e.value instanceof Boolean b) return b ? "vrai" : "faux";
        return String.valueOf(e.value);
    }

    @Override
    public String visitVariable(Expr.Variable e) { return e.name; }

    @Override
    public String visitUnary(Expr.Unary e) { return "(" + symbol(e.op) + " " + print(e.right) + ")"; }

    @Override
    public String visitBinary(Expr.Binary e) {
        return "(" + symbol(e.op) + " " + print(e.left) + " " + print(e.right) + ")";
    }

    @Override
    public String visitCall(Expr.Call e) { return "(appel " + e.name + list(e.args) + ")"; }

    @Override
    public String visitIndex(Expr.Index e) { return "(indice " + print(e.target) + " " + print(e.index) + ")"; }

    @Override
    public String visitArrayLit(Expr.ArrayLit e) { return "(tableau" + list(e.elements) + ")"; }

    @Override
    public String visitNewArray(Expr.NewArray e) { return "(nouveau " + e.elementType + " " + print(e.size) + ")"; }

    private String list(List<Expr> es) {
        return es.stream().map(a -> " " + print(a)).collect(Collectors.joining());
    }

    static String symbol(TokenType op) {
        return switch (op) {
            case PLUS -> "+";
            case MOINS -> "-";
            case ETOILE -> "*";
            case SLASH -> "/";
            case MODULO -> "%";
            case EGAL_EGAL -> "==";
            case DIFF -> "!=";
            case NON -> "!";
            case INF -> "<";
            case INF_EGAL -> "<=";
            case SUP -> ">";
            case SUP_EGAL -> ">=";
            case ET -> "&&";
            case OU -> "||";
            default -> op.name();
        };
    }
}
