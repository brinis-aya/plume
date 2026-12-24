package plume;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;
import static plume.Programs.error;
import static plume.Programs.run;

/** Fonctions prédéfinies sur les textes (les deux moteurs, via Programs.run). */
class TexteTest {

    @Test
    void majusculesEtMinuscules() {
        assertEquals("PLUME ÉTÉ\nplume été\n", run("""
                var s: texte = "Plume été";
                afficher(majuscules(s)); afficher(minuscules(s));
                """));
    }

    @Test
    void contient() {
        assertEquals("vrai\nfaux\nvrai\n", run("""
                afficher(contient("bonjour", "jour"));
                afficher(contient("bonjour", "nuit"));
                afficher(contient("abc", ""));
                """));
    }

    @Test
    void sousTexte() {
        assertEquals("Plu\nme\n\n", run("""
                var s: texte = "Plume";
                afficher(sous_texte(s, 0, 3)); afficher(sous_texte(s, 3, taille(s))); afficher(sous_texte(s, 2, 2));
                """));
    }

    @Test
    void palindromeAvecUneBoucle() {
        assertEquals("vrai\nfaux\n", run("""
                fonction palindrome(s: texte): booleen {
                    var n: entier = taille(s);
                    pour i de 0 jusqua n / 2 - 1 {
                        si (sous_texte(s, i, i + 1) != sous_texte(s, n - 1 - i, n - i)) { retour faux; }
                    }
                    retour vrai;
                }
                afficher(palindrome("kayak")); afficher(palindrome("plume"));
                """));
    }

    @Test
    void sousTexteHorsLimites() {
        assertTrue(error("afficher(sous_texte(\"abc\", 1, 5));").endsWith("sous_texte(1, 5) hors limites (taille 3)"));
        assertTrue(error("afficher(sous_texte(\"abc\", 2, 1));").endsWith("sous_texte(2, 1) hors limites (taille 3)"));
        assertTrue(error("afficher(sous_texte(\"abc\", -1, 1));").endsWith("sous_texte(-1, 1) hors limites (taille 3)"));
    }

    @Test
    void position() {
        assertEquals("1\n-1\n0\n", run("""
                afficher(position("banane", "an"));
                afficher(position("banane", "x"));
                afficher(position("banane", ""));
                """));
    }

    /** Le résultat est un vrai entier : arithmétique, comparaison et indice de sous_texte. */
    @Test
    void positionDansUnCalcul() {
        assertEquals("plume\nexemple.fr\nvrai\n", run("""
                var mail: texte = "plume@exemple.fr";
                var p: entier = position(mail, "@");
                afficher(sous_texte(mail, 0, p)); afficher(sous_texte(mail, p + 1, taille(mail)));
                afficher(position(mail, "#") == -1);
                """));
    }

    @Test
    void remplacer() {
        assertEquals("bonono\nbnn\nbanana\na-b-c\n", run("""
                afficher(remplacer("banana", "a", "o"));
                afficher(remplacer("banana", "a", ""));
                afficher(remplacer("banana", "x", "o"));
                afficher(remplacer("a.b.c", ".", "-"));
                """));
    }

    /** Un motif vide est trouvé avant chaque caractère et à la fin. */
    @Test
    void remplacerUnMotifVide() {
        assertEquals("-a-b-\n", run("afficher(remplacer(\"ab\", \"\", \"-\"));"));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiterString = "=>", value = {
            "afficher(majuscules(3));             => type texte attendu, entier trouvé",
            "afficher(contient(\"a\"));           => la fonction 'contient' attend 2 argument(s), 1 donné(s)",
            "afficher(sous_texte(\"a\", 0, vrai)); => type entier attendu, booleen trouvé",
            "afficher(position(\"a\", 1));         => type texte attendu, entier trouvé",
            "afficher(remplacer(\"a\", \"b\"));     => la fonction 'remplacer' attend 3 argument(s), 2 donné(s)",
            "var x: entier = majuscules(\"a\");   => type entier attendu, texte trouvé",
            "fonction contient(x: entier): entier { retour x; } => 'contient' est une fonction prédéfinie"})
    void erreursDeType(String src, String detail) {
        String msg = assertThrows(LangError.class, () -> Plume.compile(src)).getMessage();
        assertTrue(msg.endsWith(" : " + detail), msg);
    }
}
