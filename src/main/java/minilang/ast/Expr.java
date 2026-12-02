package minilang.ast;

import minilang.lexer.TokenType;

import java.util.List;

/** Nœud d'expression de l'AST. Chaque sous-classe accepte un {@link Visitor}. */
public abstract class Expr {
    /** Position du premier token de l'expression. */
    public final int line, col;

    protected Expr(int line, int col) {
        this.line = line;
        this.col = col;
    }

    public abstract <R> R accept(Visitor<R> v);

    public interface Visitor<R> {
        R visitLiteral(Literal e);
        R visitVariable(Variable e);
        R visitUnary(Unary e);
        R visitBinary(Binary e);
        R visitCall(Call e);
    }

    /** Constante : Long, Boolean ou String. */
    public static final class Literal extends Expr {
        public final Object value;

        public Literal(Object value, int line, int col) {
            super(line, col);
            this.value = value;
        }

        public <R> R accept(Visitor<R> v) { return v.visitLiteral(this); }
    }

    public static final class Variable extends Expr {
        public final String name;

        public Variable(String name, int line, int col) {
            super(line, col);
            this.name = name;
        }

        public <R> R accept(Visitor<R> v) { return v.visitVariable(this); }
    }

    public static final class Unary extends Expr {
        public final TokenType op;
        public final Expr right;

        public Unary(TokenType op, Expr right, int line, int col) {
            super(line, col);
            this.op = op;
            this.right = right;
        }

        public <R> R accept(Visitor<R> v) { return v.visitUnary(this); }
    }

    /** Opération binaire. La position est celle de l'opérande gauche ; opLine/opCol celle de l'opérateur. */
    public static final class Binary extends Expr {
        public final Expr left;
        public final TokenType op;
        public final Expr right;
        public final int opLine, opCol;

        public Binary(Expr left, TokenType op, Expr right, int opLine, int opCol) {
            super(left.line, left.col);
            this.left = left;
            this.op = op;
            this.right = right;
            this.opLine = opLine;
            this.opCol = opCol;
        }

        public <R> R accept(Visitor<R> v) { return v.visitBinary(this); }
    }

    public static final class Call extends Expr {
        public final String name;
        public final List<Expr> args;

        public Call(String name, List<Expr> args, int line, int col) {
            super(line, col);
            this.name = name;
            this.args = List.copyOf(args);
        }

        public <R> R accept(Visitor<R> v) { return v.visitCall(this); }
    }
}
