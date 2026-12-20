package plume.interp;

import plume.LangError;

/**
 * Opérations primitives partagées par l'interpréteur d'arbre, la machine virtuelle et l'optimiseur :
 * une seule définition de la sémantique (et des messages d'erreur) pour les trois.
 */
public final class Ops {

    private Ops() { }

    /** + : concaténation si l'un des deux est un texte, sinon addition entière. */
    public static Object add(Object l, Object r, int line, int col) {
        if (l instanceof String || r instanceof String) return Interpreter.str(l) + Interpreter.str(r);
        try {
            return Math.addExact((Long) l, (Long) r);
        } catch (ArithmeticException e) {
            throw overflow(line, col);
        }
    }

    public static Long sub(long l, long r, int line, int col) {
        try {
            return Math.subtractExact(l, r);
        } catch (ArithmeticException e) {
            throw overflow(line, col);
        }
    }

    public static Long mul(long l, long r, int line, int col) {
        try {
            return Math.multiplyExact(l, r);
        } catch (ArithmeticException e) {
            throw overflow(line, col);
        }
    }

    public static Long div(long l, long r, int line, int col) {
        if (r == 0) throw new LangError("division par zéro", line, col);
        try {
            return Math.divideExact(l, r);
        } catch (ArithmeticException e) {
            throw overflow(line, col);
        }
    }

    public static Long mod(long l, long r, int line, int col) {
        if (r == 0) throw new LangError("division par zéro", line, col);
        return l % r;
    }

    public static Long neg(long v, int line, int col) {
        try {
            return Math.negateExact(v);
        } catch (ArithmeticException e) {
            throw overflow(line, col);
        }
    }

    /** taille(t) : longueur d'un tableau ou d'un texte. */
    public static Long taille(Object v) {
        // shortcut: compte les unités UTF-16 (un emoji vaut 2), passer aux code points si besoin
        return (long) (v instanceof String s ? s.length() : ((Object[]) v).length);
    }

    public static int checkIndex(int length, long i, int line, int col) {
        if (i < 0 || i >= length) throw new LangError("indice " + i + " hors limites (taille " + length + ")", line, col);
        return (int) i;
    }

    public static int checkSize(long n, int line, int col) {
        if (n < 0) throw new LangError("taille de tableau négative : " + n, line, col);
        if (n > Interpreter.MAX_TAILLE) throw new LangError("taille de tableau trop grande : " + n, line, col);
        return (int) n;
    }

    private static LangError overflow(int line, int col) {
        return new LangError("dépassement de capacité entière", line, col);
    }
}
