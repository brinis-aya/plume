package plume;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static plume.Programs.run;

/** Boucle 'pour' (traduite en tantque par le parser) et instruction 'sortir'. */
class LoopTest {

    @Test
    void pourBornesIncluses() {
        assertEquals("1 2 3 4 \n", run("var s: texte = \"\"; pour i de 1 jusqua 4 { s = s + i + \" \"; } afficher(s);"));
    }

    @Test
    void pourIntervalleVide() {
        assertEquals("rien\n", run("pour i de 5 jusqua 4 { afficher(i); } afficher(\"rien\");"));
    }

    @Test
    void laBorneNEstEvalueeQuUneFois() {
        assertEquals("borne\n6\n", run("""
                fonction borne(): entier { afficher("borne"); retour 3; }
                var s: entier = 0;
                pour i de 1 jusqua borne() { s = s + i; }
                afficher(s);
                """));
    }

    @Test
    void pourImbriquesEtVariableLocaleALaBoucle() {
        assertEquals("9\n", run("""
                var n: entier = 0;
                pour i de 1 jusqua 3 { pour j de 1 jusqua 3 { n = n + 1; } }
                afficher(n);
                """));
        assertTrue(Programs.error("pour i de 1 jusqua 2 { } afficher(i);").endsWith("variable 'i' non déclarée"));
    }

    @Test
    void sortirQuitteLaBoucleLaPlusInterne() {
        assertEquals("1-1 2-1 3-1 \n", run("""
                var s: texte = "";
                pour i de 1 jusqua 3 {
                    pour j de 1 jusqua 3 { si (j == 2) { sortir; } s = s + i + "-" + j + " "; }
                }
                afficher(s);
                """));
    }

    @Test
    void sortirDUnTantqueInfini() {
        assertEquals("5\n", run("var i: entier = 0; tantque (vrai) { i = i + 1; si (i == 5) { sortir; } } afficher(i);"));
    }

    @Test
    void sortirDansUneFonctionAppeleeDepuisUneBoucleEstRefuse() {
        assertTrue(assertThrows(LangError.class, () -> Plume.compile("fonction f() { sortir; } tantque (vrai) { f(); }"))
                .getMessage().endsWith("'sortir' en dehors d'une boucle"));
    }

    @Test
    void retourDepuisUnPour() {
        assertEquals("4\n", run("""
                fonction premierCarreSup(n: entier): entier {
                    pour i de 0 jusqua n { si (i * i > n) { retour i; } }
                    retour -1;
                }
                afficher(premierCarreSup(10));
                """));
    }

    @Test
    void pourAvecBorneNonEntiere() {
        assertTrue(assertThrows(LangError.class, () -> Plume.compile("pour i de 1 jusqua \"x\" { }"))
                .getMessage().equals("Erreur ligne 1, col 20 : type entier attendu, texte trouvé"));
    }
}
