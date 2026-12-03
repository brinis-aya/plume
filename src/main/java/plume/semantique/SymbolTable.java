package plume.semantique;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Table des symboles : une pile de portées. La portée du bas est la portée globale.
 * Générique : le vérificateur de types y range des {@link plume.ast.Type}, l'interpréteur des valeurs.
 */
public final class SymbolTable<T> {

    private final Deque<Map<String, T>> scopes = new ArrayDeque<>();

    public SymbolTable() {
        this(new HashMap<>());
    }

    /** Crée une table dont la portée globale est la map donnée (partagée, pas copiée). */
    public SymbolTable(Map<String, T> globals) {
        scopes.push(globals);
    }

    public Map<String, T> globals() { return scopes.getLast(); }

    public void enter() { scopes.push(new HashMap<>()); }

    /** Ferme la portée courante et la renvoie (le vérificateur y cherche les variables jamais lues). */
    public Map<String, T> exit() { return scopes.pop(); }

    public int depth() { return scopes.size(); }

    /** Déclare dans la portée courante ; false si le nom y existe déjà. */
    public boolean declare(String name, T value) {
        return scopes.peek().putIfAbsent(name, value) == null;
    }

    /** Cherche de la portée la plus interne vers la globale ; null si absent. */
    public T lookup(String name) {
        for (Map<String, T> scope : scopes) {
            if (scope.containsKey(name)) return scope.get(name);
        }
        return null;
    }

    /** Modifie la variable dans la portée la plus interne qui la contient ; false si absente. */
    public boolean assign(String name, T value) {
        for (Map<String, T> scope : scopes) {
            if (scope.containsKey(name)) {
                scope.put(name, value);
                return true;
            }
        }
        return false;
    }
}
