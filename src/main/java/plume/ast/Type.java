package plume.ast;

/**
 * Les types du langage : trois types de base, VIDE (fonction sans valeur de retour),
 * et les tableaux, qui s'imbriquent (entier[][]).
 * Interface scellée : le compilateur Java vérifie qu'il n'existe pas d'autre sorte de type.
 */
public sealed interface Type permits Type.Prim, Type.Tableau {

    Type ENTIER = Prim.ENTIER;
    Type BOOLEEN = Prim.BOOLEEN;
    Type TEXTE = Prim.TEXTE;
    Type VIDE = Prim.VIDE;

    /** Valeur d'un élément de tableau créé avec 'nouveau'. */
    Object defaultValue();

    enum Prim implements Type {
        ENTIER("entier", 0L), BOOLEEN("booleen", false), TEXTE("texte", ""), VIDE("vide", null);

        private final String nom;
        private final Object defaut;

        Prim(String nom, Object defaut) {
            this.nom = nom;
            this.defaut = defaut;
        }

        @Override
        public Object defaultValue() { return defaut; }

        @Override
        public String toString() { return nom; }
    }

    record Tableau(Type element) implements Type {
        @Override
        public Object defaultValue() { return new Object[0]; }

        @Override
        public String toString() { return element + "[]"; }
    }

    /** Type d'une constante littérale (Long, Boolean ou String). */
    static Type of(Object value) {
        if (value instanceof Long) return ENTIER;
        if (value instanceof Boolean) return BOOLEEN;
        if (value instanceof String) return TEXTE;
        return VIDE;
    }
}
