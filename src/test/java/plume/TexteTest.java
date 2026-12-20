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

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiterString = "=>", value = {
            "afficher(majuscules(3));             => type texte attendu, entier trouvé",
            "afficher(contient(\"a\"));           => la fonction 'contient' attend 2 argument(s), 1 donné(s)",
            "afficher(sous_texte(\"a\", 0, vrai)); => type entier attendu, booleen trouvé",
            "var x: entier = majuscules(\"a\");   => type entier attendu, texte trouvé",
            "fonction contient(x: entier): entier { retour x; } => 'contient' est une fonction prédéfinie"})
    void erreursDeType(String src, String detail) {
        String msg = assertThrows(LangError.class, () -> Plume.compile(src)).getMessage();
        assertTrue(msg.endsWith(" : " + detail), msg);
    }
}
