package plume;

/** Problème qui n'empêche pas l'exécution (variable inutilisée, code inaccessible). */
public record Avertissement(String detail, int line, int col) {

    @Override
    public String toString() {
        return "Avertissement ligne " + line + ", col " + col + " : " + detail;
    }
}
