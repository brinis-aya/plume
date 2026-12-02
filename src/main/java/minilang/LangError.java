package minilang;

/** Erreur du langage (lexicale, syntaxique, sémantique ou d'exécution), toujours localisée. */
public class LangError extends RuntimeException {
    private final int line;
    private final int col;
    private final String detail;

    public LangError(String detail, int line, int col) {
        super("Erreur ligne " + line + ", col " + col + " : " + detail);
        this.detail = detail;
        this.line = line;
        this.col = col;
    }

    public int line() { return line; }
    public int col() { return col; }
    public String detail() { return detail; }
}
