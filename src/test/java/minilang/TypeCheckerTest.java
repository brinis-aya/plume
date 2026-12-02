package minilang;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static minilang.Programs.error;
import static org.junit.jupiter.api.Assertions.*;

class TypeCheckerTest {

    private static void ok(String src) {
        assertDoesNotThrow(() -> MiniLang.compile(src));
    }

    private static String typeError(String src) {
        return assertThrows(LangError.class, () -> MiniLang.compile(src)).getMessage();
    }

    @Test
    void messageExactDuCahierDesCharges() {
        String src = """
                fonction f(n: entier): texte {
                    retour "ok";
                }
                var t: texte =  n2();
                fonction n2(): entier { retour 2; }
                """;
        assertEquals("Erreur ligne 4, col 17 : type texte attendu, entier trouvé", typeError(src));
    }

    @Test
    void positionDUneExpressionBinaireEstSonPremierToken() {
        assertEquals("Erreur ligne 2, col 16 : type texte attendu, entier trouvé",
                typeError("var n: entier = 1;\nvar t: texte = n * 2;"));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiterString = "=>", value = {
            "var x: entier = vrai;               => type entier attendu, booleen trouvé",
            "var b: booleen = 1;                 => type booleen attendu, entier trouvé",
            "var x: entier = 1 + vrai;           => type entier attendu, booleen trouvé",
            "var x: entier = 1 - \"a\";          => type entier attendu, texte trouvé",
            "var b: booleen = !1;                => type booleen attendu, entier trouvé",
            "var x: entier = -faux;              => type entier attendu, booleen trouvé",
            "var b: booleen = 1 && vrai;         => type booleen attendu, entier trouvé",
            "var b: booleen = 1 < vrai;          => type entier attendu, booleen trouvé",
            "var b: booleen = 1 == \"1\";        => type entier attendu, texte trouvé",
            "si (1) { }                          => type booleen attendu, entier trouvé",
            "tantque (\"x\") { }                 => type booleen attendu, texte trouvé",
            "afficher(y);                        => variable 'y' non déclarée",
            "y = 3;                              => variable 'y' non déclarée",
            "var x: entier = 1; x = vrai;        => type entier attendu, booleen trouvé",
            "var x: entier = 1; var x: entier = 2; => variable 'x' déjà déclarée dans cette portée",
            "retour 1;                           => 'retour' en dehors d'une fonction",
            "f();                                => fonction 'f' non définie"})
    void erreursDeType(String src, String detail) {
        assertTrue(typeError(src).endsWith(" : " + detail), () -> typeError(src));
    }

    @Test
    void concatenationAccepteTousLesTypes() {
        ok("var t: texte = \"a\" + 1 + vrai; var u: texte = 1 + \"a\";");
    }

    @Test
    void concatenationRefuseLeVide() {
        assertTrue(typeError("fonction p() { } var t: texte = \"a\" + p();").endsWith("type texte attendu, vide trouvé"));
        assertTrue(typeError("fonction p() { } var t: texte = p() + \"a\";").endsWith("type texte attendu, vide trouvé"));
    }

    @Test
    void comparaisonAvecLeVideRefusee() {
        assertTrue(typeError("fonction p() { } var b: booleen = p() == 1;").endsWith("type entier attendu, vide trouvé"));
    }

    @Test
    void afficherUneValeurVideRefuse() {
        assertTrue(typeError("fonction p() { } afficher(p());").endsWith("impossible d'afficher une valeur vide"));
    }

    @Test
    void nombreDArguments() {
        assertTrue(typeError("fonction f(a: entier): entier { retour a; } afficher(f(1, 2));")
                .endsWith("la fonction 'f' attend 1 argument(s), 2 donné(s)"));
    }

    @Test
    void typeDArgument() {
        assertEquals("Erreur ligne 1, col 56 : type entier attendu, texte trouvé",
                typeError("fonction f(a: entier): entier { retour a; } afficher(f(\"x\"));"));
    }

    @Test
    void typeDeRetour() {
        assertTrue(typeError("fonction f(): entier { retour vrai; }").endsWith("type entier attendu, booleen trouvé"));
        assertTrue(typeError("fonction f(): entier { retour; }").endsWith("valeur de type entier attendue après 'retour'"));
        assertTrue(typeError("fonction f() { retour 1; }").endsWith("la fonction 'f' ne retourne pas de valeur"));
    }

    @Test
    void tousLesCheminsDoiventRetourner() {
        assertTrue(typeError("fonction f(n: entier): entier { si (n > 0) { retour 1; } }")
                .endsWith("la fonction 'f' doit retourner une valeur de type entier dans tous les cas"));
        ok("fonction f(n: entier): entier { si (n > 0) { retour 1; } sinon { retour 2; } }");
        ok("fonction f(n: entier): entier { { retour 1; } }");
    }

    @Test
    void doublons() {
        assertTrue(typeError("fonction f() { } fonction f() { }").endsWith("fonction 'f' déjà définie"));
        assertTrue(typeError("fonction f(a: entier, a: texte) { }").endsWith("paramètre 'a' déjà déclaré"));
    }

    @Test
    void portees() {
        // masquage dans une portée interne autorisé, variable invisible hors de son bloc
        ok("var x: entier = 1; { var x: texte = \"a\"; afficher(x); } afficher(x + 1);");
        assertTrue(error("{ var y: entier = 1; } afficher(y);").endsWith("variable 'y' non déclarée"));
    }

    @Test
    void uneFonctionNeVoitPasLesVariablesLocalesDeLAppelant() {
        assertTrue(typeError("fonction f(): entier { retour z; } { var z: entier = 1; afficher(f()); }")
                .endsWith("variable 'z' non déclarée"));
    }

    @Test
    void recursiviteCroiseeAcceptee() {
        ok("""
                fonction pair(n: entier): booleen { si (n == 0) { retour vrai; } retour impair(n - 1); }
                fonction impair(n: entier): booleen { si (n == 0) { retour faux; } retour pair(n - 1); }
                """);
    }
}
