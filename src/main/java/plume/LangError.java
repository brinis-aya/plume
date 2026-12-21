package plume;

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

    /** Le message suivi de la ligne fautive du source et d'un '^' sous la colonne. */
    public String render(String source) {
        return getMessage() + extrait(source, line, col);
    }

    /**
     * Ligne {@code line} de {@code source} avec un '^' sous la colonne {@code col} (comptées à partir de 1),
     * précédée d'un saut de ligne, ou chaîne vide si la ligne n'existe pas.
     */
    public static String extrait(String source, int line, int col) {
        String[] lines = source.split("\n", -1); // comme le lexer : seul '\n' change de ligne
        if (line < 1 || line > lines.length) return "";
        String text = lines[line - 1].stripTrailing();
        StringBuilder marge = new StringBuilder();
        // on recopie les tabulations pour que le '^' reste aligné quelle que soit leur largeur à l'écran
        for (int i = 0; i < col - 1; i++) marge.append(i < text.length() && text.charAt(i) == '\t' ? '\t' : ' ');
        // largeur du plus grand numéro du fichier : toutes les gouttières d'un même fichier sont alignées
        String num = String.format("%" + String.valueOf(lines.length).length() + "d", line);
        return "\n " + num + " | " + text + "\n " + " ".repeat(num.length()) + " | " + marge + "^";
    }
}
