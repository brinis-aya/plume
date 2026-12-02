package minilang.ast;

/** Les types du langage. VIDE est le « type » d'une fonction sans valeur de retour. */
public enum Type {
    ENTIER("entier"), BOOLEEN("booleen"), TEXTE("texte"), VIDE("vide");

    private final String nom;

    Type(String nom) { this.nom = nom; }

    /** Type d'une valeur à l'exécution (Long, Boolean ou String). */
    public static Type of(Object value) {
        if (value instanceof Long) return ENTIER;
        if (value instanceof Boolean) return BOOLEEN;
        if (value instanceof String) return TEXTE;
        return VIDE;
    }

    @Override
    public String toString() { return nom; }
}
