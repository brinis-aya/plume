package plume;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;
import static plume.Programs.error;
import static plume.Programs.run;

class ArrayTest {

    private static String typeError(String src) {
        return assertThrows(LangError.class, () -> Plume.compile(src)).getMessage();
    }

    @Test
    void litteralIndexEtTaille() {
        assertEquals("[3, 1, 4]\n1\n3\n", run("var t: entier[] = [3, 1, 4]; afficher(t); afficher(t[1]); afficher(taille(t));"));
    }

    @Test
    void tailleDUnTexte() {
        assertEquals("5\n0\n10\n", run("var s: texte = \"Plume\"; afficher(taille(s)); afficher(taille(\"\")); afficher(taille(s + \" VM\") + 2);"));
    }

    @Test
    void nouveauRemplitAvecLesValeursParDefaut() {
        assertEquals("[0, 0, 0]\n[faux, faux]\n[, ]\n[[], []]\n", run("""
                afficher(nouveau entier[3]); afficher(nouveau booleen[2]);
                afficher(nouveau texte[2]); afficher(nouveau entier[2][]);
                """));
    }

    @Test
    void affectationDUnElement() {
        assertEquals("[1, 20, 3]\n", run("var t: entier[] = [1, 2, 3]; t[1] = t[1] * 10; afficher(t);"));
    }

    @Test
    void tableauxADeuxDimensions() {
        assertEquals("[[1, 2], [3, 9]]\n4\n", run("""
                var m: entier[][] = [[1, 2], [3, 4]];
                m[1][1] = 9;
                afficher(m);
                afficher(taille(m[0]) + taille(m));
                """));
    }

    @Test
    void passageParReference() {
        assertEquals("[0, 99]\n", run("""
                fonction remplir(t: entier[]) { t[1] = 99; }
                var a: entier[] = nouveau entier[2];
                remplir(a);
                afficher(a);
                """));
    }

    @Test
    void egaliteParReference() {
        assertEquals("vrai\nfaux\n", run("var a: entier[] = [1]; var b: entier[] = a; afficher(a == b); afficher(a == [1]);"));
    }

    @Test
    void fonctionQuiRenvoieUnTableau() {
        assertEquals("[1, 4, 9, 16]\n", run("""
                fonction carres(n: entier): entier[] {
                    var t: entier[] = nouveau entier[n];
                    pour i de 0 jusqua n - 1 { t[i] = (i + 1) * (i + 1); }
                    retour t;
                }
                afficher(carres(4));
                """));
    }

    @Test
    void concatenationDUnTableau() {
        assertEquals("t = [vrai, faux]\n", run("afficher(\"t = \" + [vrai, faux]);"));
    }

    @Test
    void indiceHorsLimitesALaPositionDuCrochet() {
        assertEquals("Erreur ligne 2, col 11 : indice 3 hors limites (taille 3)",
                error("var t: entier[] = [1, 2, 3];\nafficher(t[3]);"));
        assertTrue(error("var t: entier[] = [1]; t[-1] = 0;").endsWith("indice -1 hors limites (taille 1)"));
    }

    @Test
    void tailleNegativeOuTropGrande() {
        assertTrue(error("var n: entier = -2; var t: entier[] = nouveau entier[n];").endsWith("taille de tableau négative : -2"));
        assertTrue(error("var t: entier[] = nouveau entier[100000000];").endsWith("taille de tableau trop grande : 100000000"));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiterString = "=>", value = {
            "var t: entier[] = [1, vrai];             => type entier attendu, booleen trouvé",
            "var t: entier[] = [\"a\"];               => type entier[] attendu, texte[] trouvé",
            "var t: entier[] = nouveau entier[vrai];  => type entier attendu, booleen trouvé",
            "var x: entier = 3; afficher(x[0]);       => type tableau attendu, entier trouvé",
            "var t: entier[] = [1]; afficher(t[\"0\"]); => type entier attendu, texte trouvé",
            "var t: entier[] = [1]; t[0] = \"a\";     => type entier attendu, texte trouvé",
            "afficher(taille(3));                     => type tableau ou texte attendu, entier trouvé",
            "afficher(taille([1], [2]));              => la fonction 'taille' attend 1 argument(s), 2 donné(s)",
            "var m: entier[][] = nouveau entier[2];   => type entier[][] attendu, entier[] trouvé",
            "fonction taille(x: entier): entier { retour x; } => 'taille' est une fonction prédéfinie"})
    void erreursDeTypeSurLesTableaux(String src, String detail) {
        String msg = typeError(src);
        assertTrue(msg.endsWith(" : " + detail), msg);
    }

    @Test
    void tableauVideInterdit() {
        assertTrue(typeError("var t: entier[] = [];").endsWith("tableau vide : utilisez 'nouveau type[taille]'"));
    }

    @Test
    void tableauDeValeursVidesInterdit() {
        assertTrue(typeError("fonction p() { } var t: entier[] = [p()];")
                .endsWith("un tableau ne peut pas contenir de valeur vide"));
    }
}
