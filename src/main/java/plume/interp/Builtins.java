package plume.interp;

import plume.LangError;
import plume.ast.Type;

import java.util.List;
import java.util.Locale;

/**
 * Fonctions prédéfinies sur les textes, partagées par le vérificateur de types,
 * l'interpréteur d'arbre et la VM (instruction BUILTIN k = ALL.get(k)).
 * 'taille' reste à part : elle accepte un tableau ou un texte.
 */
public final class Builtins {

    private Builtins() { }

    @FunctionalInterface
    public interface Impl {
        Object apply(Object[] args, int line, int col);
    }

    public record Builtin(String name, List<Type> params, Type returnType, Impl impl) { }

    public static final List<Builtin> ALL = List.of(
            new Builtin("majuscules", List.of(Type.TEXTE), Type.TEXTE,
                    (a, l, c) -> ((String) a[0]).toUpperCase(Locale.ROOT)),
            new Builtin("minuscules", List.of(Type.TEXTE), Type.TEXTE,
                    (a, l, c) -> ((String) a[0]).toLowerCase(Locale.ROOT)),
            new Builtin("contient", List.of(Type.TEXTE, Type.TEXTE), Type.BOOLEEN,
                    (a, l, c) -> ((String) a[0]).contains((String) a[1])),
            new Builtin("sous_texte", List.of(Type.TEXTE, Type.ENTIER, Type.ENTIER), Type.TEXTE,
                    Builtins::sousTexte),
            // indice de la première occurrence, ou -1 (un entier Plume est un Long)
            new Builtin("position", List.of(Type.TEXTE, Type.TEXTE), Type.ENTIER,
                    (a, l, c) -> (long) ((String) a[0]).indexOf((String) a[1])),
            // toutes les occurrences, motif pris littéralement (pas une expression régulière)
            new Builtin("remplacer", List.of(Type.TEXTE, Type.TEXTE, Type.TEXTE), Type.TEXTE,
                    (a, l, c) -> ((String) a[0]).replace((String) a[1], (String) a[2])));

    /** Indice dans ALL, ou -1 si ce n'est pas une fonction prédéfinie. */
    public static int index(String name) {
        for (int i = 0; i < ALL.size(); i++) if (ALL.get(i).name().equals(name)) return i;
        return -1;
    }

    /** sous_texte(s, debut, fin) : caractères de debut (inclus) à fin (exclu). */
    private static Object sousTexte(Object[] a, int line, int col) {
        String s = (String) a[0];
        long debut = (Long) a[1], fin = (Long) a[2];
        if (debut < 0 || fin > s.length() || debut > fin) {
            throw new LangError("sous_texte(" + debut + ", " + fin + ") hors limites (taille " + s.length() + ")", line, col);
        }
        return s.substring((int) debut, (int) fin);
    }
}
