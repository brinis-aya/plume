package plume.ast;

import plume.lexer.TokenType;

import java.util.List;

/** Nœud d'expression de l'AST. Chaque sous-classe accepte un {@link Visitor}. */
public abstract class Expr {
    /** Position du premier token de l'expression (utilisée pour les erreurs de type). */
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
        R visitIndex(Index e);
        R visitArrayLit(ArrayLit e);
        R visitNewArray(NewArray e);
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

    /** Opération binaire. opLine/opCol : position de l'opérateur, pour les erreurs d'exécution. */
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

    /** tableau[indice] ; opLine/opCol : position du '['. */
    public static final class Index extends Expr {
        public final Expr target;
        public final Expr index;
        public final int opLine, opCol;

        public Index(Expr target, Expr index, int opLine, int opCol) {
            super(target.line, target.col);
            this.target = target;
            this.index = index;
            this.opLine = opLine;
            this.opCol = opCol;
        }

        public <R> R accept(Visitor<R> v) { return v.visitIndex(this); }
    }

    /** [e1, e2, ...] (jamais vide : le type vient du premier élément). */
    public static final class ArrayLit extends Expr {
        public final List<Expr> elements;

        public ArrayLit(List<Expr> elements, int line, int col) {
            super(line, col);
            this.elements = List.copyOf(elements);
        }

        public <R> R accept(Visitor<R> v) { return v.visitArrayLit(this); }
    }

    /** nouveau entier[taille] : tableau de 'taille' éléments de type elementType, à leur valeur par défaut. */
    public static final class NewArray extends Expr {
        public final Type elementType;
        public final Expr size;

        public NewArray(Type elementType, Expr size, int line, int col) {
            super(line, col);
            this.elementType = elementType;
            this.size = size;
        }

        public <R> R accept(Visitor<R> v) { return v.visitNewArray(this); }
    }
}
