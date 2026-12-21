package plume;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Reprise sur erreur (plusieurs erreurs en une passe) et avertissements. */
class DiagnosticsTest {

    private static List<String> errors(String src) {
        LangError e = assertThrows(LangError.class, () -> Plume.compile(src));
        return List.of(e.getMessage().split("\n"));
    }

    private static List<String> warnings(String src) {
        return Plume.compile(src).warnings().stream().map(Avertissement::toString).toList();
    }

    @Test
    void plusieursErreursDeSyntaxe() {
        assertEquals(List.of(
                "Erreur ligne 2, col 1 : ';' attendu, 'var' trouvé",
                "Erreur ligne 2, col 22 : expression attendue, ')' trouvé",
                "Erreur ligne 3, col 8 : type (entier, booleen, texte) attendu, 'reel' trouvé"),
                errors("var a: entier = 1\nvar b: entier = (2 + );\nvar c: reel = 3;\nafficher(a);"));
    }

    @Test
    void erreursDeSyntaxeDansUnBloc() {
        assertEquals(2, errors("fonction f() {\n  afficher(1)\n  afficher(;\n}\n").size());
    }

    @Test
    void plusieursErreursDeType() {
        assertEquals(List.of(
                "Erreur ligne 1, col 17 : type entier attendu, texte trouvé",
                "Erreur ligne 2, col 10 : variable 'z' non déclarée",
                "Erreur ligne 3, col 5 : type booleen attendu, entier trouvé"),
                errors("var x: entier = \"a\";\nafficher(z);\nsi (x) { }\nafficher(x + 1);"));
    }

    @Test
    void pasDErreurEnCascadeApresUneDeclarationFausse() {
        // x reste déclarée (type entier) malgré l'erreur : 'afficher(x + 1)' ne produit pas d'erreur de plus
        assertEquals(1, errors("var x: entier = vrai; afficher(x + 1);").size());
    }

    @Test
    void erreursDansPlusieursFonctions() {
        assertEquals(2, errors("""
                fonction f(): entier { retour vrai; }
                fonction g() { afficher(inconnu); }
                """).size());
    }

    @Test
    void variableJamaisLue() {
        assertEquals(List.of("Avertissement ligne 1, col 1 : variable 'x' déclarée mais jamais lue",
                        "Avertissement ligne 2, col 3 : variable 'y' déclarée mais jamais lue"),
                warnings("var x: entier = 1;\n{ var y: entier = 2; y = 3; }"));
    }

    @Test
    void pasDAvertissementPourParametresUnderscoreEtCompteurs() {
        assertEquals(List.of(), warnings("""
                fonction f(inutilise: entier) { }
                var _ignore: entier = 0;
                pour i de 1 jusqua 3 { }
                f(1);
                """));
    }

    @Test
    void variableGlobaleLueDansUneFonction() {
        assertEquals(List.of(), warnings("var g: entier = 1; fonction f(): entier { retour g; } afficher(f());"));
    }

    @Test
    void codeInaccessibleApresRetourEtSortir() {
        assertEquals(List.of("Avertissement ligne 3, col 5 : code inaccessible",
                        "Avertissement ligne 6, col 26 : code inaccessible"),
                warnings("""
                        fonction f(): entier {
                            retour 1;
                            afficher(2);
                            afficher(3);
                        }
                        tantque (vrai) { sortir; afficher(f()); }
                        """));
    }

    @Test
    void lesAvertissementsNEmpechentPasLExecution() {
        assertEquals("ok\n", Programs.run("var x: entier = 1; afficher(\"ok\");"));
    }

    @Test
    void extraitAvecCaretSousLaColonne() {
        assertEquals("\n 2 | var y: texte = 1;\n   |                ^",
                LangError.extrait("var x: entier = 1;\nvar y: texte = 1;", 2, 16));
    }

    @Test
    void extraitGardeLesTabulationsEtIgnoreLeRetourChariot() {
        assertEquals("\n 1 | \tafficher(@);\n   | \t         ^", LangError.extrait("\tafficher(@);\r\n", 1, 11));
    }

    @Test
    void extraitAligneLesNumerosDeLigneAPlusieursChiffres() {
        String src = "\n".repeat(11) + "sortir;";
        assertEquals("\n 12 | sortir;\n    | ^", LangError.extrait(src, 12, 1));
    }

    @Test
    void extraitAligneLaGouttiereSurLeFichierEntier() {
        String src = "\n".repeat(11) + "sortir;";
        assertEquals("\n  9 | \n    | ^", LangError.extrait(src, 9, 1));
    }

    @Test
    void extraitVideSiLaLigneNExistePas() {
        assertEquals("", LangError.extrait("afficher(1);", 3, 1));
        assertEquals("", LangError.extrait("afficher(1);", 0, 1));
    }

    @Test
    void renderAjouteLExtraitAuMessage() {
        String src = "afficher(1 / 0);";
        LangError e = assertThrows(LangError.class, () -> Plume.run(src, System.out));
        assertEquals("Erreur ligne 1, col 12 : division par zéro\n 1 | afficher(1 / 0);\n   |            ^", e.render(src));
    }

    @Test
    void renderDePlusieursErreursDonneUnExtraitParErreur() {
        String src = "var x: entier = \"a\";\nafficher(z);";
        LangError e = assertThrows(LangError.class, () -> Plume.compile(src));
        assertEquals("""
                Erreur ligne 1, col 17 : type entier attendu, texte trouvé
                 1 | var x: entier = "a";
                   |                 ^
                Erreur ligne 2, col 10 : variable 'z' non déclarée
                 2 | afficher(z);
                   |          ^""", e.render(src));
    }
}
