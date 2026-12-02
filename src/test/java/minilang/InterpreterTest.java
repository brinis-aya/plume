package minilang;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static minilang.Programs.error;
import static minilang.Programs.run;
import static org.junit.jupiter.api.Assertions.*;

/** Programmes complets et leur sortie attendue. */
class InterpreterTest {

    @Test
    void programmeDuCahierDesCharges() throws IOException {
        String src = Files.readString(Path.of("examples/fact.ml"));
        assertEquals("fact(1) = 1\nfact(2) = 2\nfact(3) = 6\nfact(4) = 24\nfact(5) = 120\n", run(src));
    }

    @ParameterizedTest(name = "{0} = {1}")
    @CsvSource(delimiterString = "=>", value = {
            "1 + 2 * 3              => 7",
            "(1 + 2) * 3            => 9",
            "10 - 4 - 3             => 3",
            "7 / 2                  => 3",
            "-7 / 2                 => -3",
            "7 % 3                  => 1",
            "-(2 + 3)               => -5",
            "2 < 3 && 3 <= 3        => vrai",
            "4 > 5 || 5 >= 6        => faux",
            "!(1 == 1)              => faux",
            "1 != 2                 => vrai",
            "\"a\" == \"a\"         => vrai",
            "vrai == faux           => faux",
            "\"n=\" + 4 + vrai      => n=4vrai",
            "1 + 2 + \"x\"          => 3x"})
    void expressions(String expr, String expected) {
        assertEquals(expected + "\n", run("afficher(" + expr + ");"));
    }

    @Test
    void siSinonSiSinon() {
        String src = """
                fonction signe(n: entier): texte {
                    si (n < 0) { retour "negatif"; }
                    sinon si (n == 0) { retour "nul"; }
                    sinon { retour "positif"; }
                }
                afficher(signe(-5)); afficher(signe(0)); afficher(signe(9));
                """;
        assertEquals("negatif\nnul\npositif\n", run(src));
    }

    @Test
    void boucleTantque() {
        assertEquals("15\n", run("var s: entier = 0; var i: entier = 1; tantque (i <= 5) { s = s + i; i = i + 1; } afficher(s);"));
    }

    @Test
    void fibonacciRecursif() {
        String src = """
                fonction fib(n: entier): entier {
                    si (n < 2) { retour n; }
                    retour fib(n - 1) + fib(n - 2);
                }
                afficher(fib(20));
                """;
        assertEquals("6765\n", run(src));
    }

    @Test
    void recursiviteCroisee() {
        String src = """
                fonction pair(n: entier): booleen { si (n == 0) { retour vrai; } retour impair(n - 1); }
                fonction impair(n: entier): booleen { si (n == 0) { retour faux; } retour pair(n - 1); }
                afficher(pair(10)); afficher(impair(7)); afficher(pair(3));
                """;
        assertEquals("vrai\nvrai\nfaux\n", run(src));
    }

    @Test
    void pgcdEtPremiers() {
        String src = """
                fonction pgcd(a: entier, b: entier): entier {
                    tantque (b != 0) { var t: entier = b; b = a % b; a = t; }
                    retour a;
                }
                fonction premier(n: entier): booleen {
                    si (n < 2) { retour faux; }
                    var d: entier = 2;
                    tantque (d * d <= n) { si (n % d == 0) { retour faux; } d = d + 1; }
                    retour vrai;
                }
                afficher(pgcd(84, 36));
                var n: entier = 1; var liste: texte = "";
                tantque (n <= 20) { si (premier(n)) { liste = liste + n + " "; } n = n + 1; }
                afficher(liste);
                """;
        assertEquals("12\n2 3 5 7 11 13 17 19 \n", run(src));
    }

    @Test
    void portéesLocalesEtMasquage() {
        String src = """
                var x: entier = 1;
                { var x: entier = 2; afficher(x); { x = 3; afficher(x); } afficher(x); }
                afficher(x);
                """;
        assertEquals("2\n3\n3\n1\n", run(src));
    }

    @Test
    void parametresPassesParValeur() {
        String src = """
                fonction inc(n: entier): entier { n = n + 1; retour n; }
                var a: entier = 5;
                afficher(inc(a)); afficher(a);
                """;
        assertEquals("6\n5\n", run(src));
    }

    @Test
    void lesFonctionsLisentEtModifientLesGlobales() {
        String src = """
                var compteur: entier = 0;
                fonction tick() { compteur = compteur + 1; }
                tick(); tick(); tick();
                afficher(compteur);
                """;
        assertEquals("3\n", run(src));
    }

    @Test
    void retourSansValeurArreteLaFonction() {
        String src = """
                fonction p(n: entier) {
                    si (n > 2) { retour; }
                    afficher(n);
                }
                p(1); p(5); p(2);
                """;
        assertEquals("1\n2\n", run(src));
    }

    @Test
    void retourDepuisUneBoucle() {
        String src = """
                fonction premierMultiple(k: entier): entier {
                    var i: entier = 1;
                    tantque (vrai) { si (i % k == 0) { retour i; } i = i + 1; }
                    retour -1;
                }
                afficher(premierMultiple(7));
                """;
        assertEquals("7\n", run(src));
    }

    @Test
    void courtCircuitDesOperateursLogiques() {
        String src = """
                fonction boum(): booleen { afficher("evalue"); retour vrai; }
                afficher(faux && boum());
                afficher(vrai || boum());
                afficher(vrai && boum());
                """;
        assertEquals("faux\nvrai\nevalue\nvrai\n", run(src));
    }

    @Test
    void echappementsDansLesChaines() {
        assertEquals("a\tb\n\"c\"\n", run("afficher(\"a\\tb\\n\\\"c\\\"\");"));
    }

    @Test
    void divisionParZeroALaBonnePosition() {
        assertEquals("Erreur ligne 2, col 17 : division par zéro",
                error("var z: entier = 0;\nafficher(10 + 4 / z);"));
        assertTrue(error("var z: entier = 0; afficher(1 % z);").endsWith("division par zéro"));
    }

    @Test
    void divisionParZeroConstanteResteUneErreurDExecution() {
        assertEquals("Erreur ligne 1, col 12 : division par zéro", error("afficher(1 / 0);"));
    }

    @Test
    void depassementDeCapacite() {
        assertTrue(error("var x: entier = 9223372036854775807; afficher(x + 1);").endsWith("dépassement de capacité entière"));
        assertTrue(error("var x: entier = 4611686018427387904; afficher(x * 2);").endsWith("dépassement de capacité entière"));
    }

    @Test
    void recursionInfinie() {
        assertTrue(error("fonction f(n: entier): entier { retour f(n + 1); } afficher(f(0));")
                .contains("récursion trop profonde dans 'f'"));
    }
}
