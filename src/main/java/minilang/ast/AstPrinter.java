package minilang.ast;

import minilang.lexer.TokenType;

import java.util.stream.Collectors;

/** Affiche une expression en notation préfixée parenthésée, ex. (+ 1 (* 2 3)). Sert aux tests et au débogage. */
public final class AstPrinter implements Expr.Visitor<String> {

    public String print(Expr e) { return e.accept(this); }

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
    public String visitCall(Expr.Call e) {
        return "(appel " + e.name + e.args.stream().map(a -> " " + print(a)).collect(Collectors.joining()) + ")";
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
