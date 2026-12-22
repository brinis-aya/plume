package plume;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class MainTest {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int exec(String... args) {
        return Main.execute(args, new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
    }

    private String err() { return err.toString(StandardCharsets.UTF_8); }

    @Test
    void executeLExemple() {
        assertEquals(0, exec("examples/fact.plm"));
        assertTrue(out.toString(StandardCharsets.UTF_8).endsWith("fact(5) = 120\n"));
    }

    @Test
    void erreurDuProgrammeSurStderr(@TempDir Path dir) throws IOException {
        Path f = dir.resolve("faux.plm");
        Files.writeString(f, "var x: texte = 1;");
        assertEquals(1, exec(f.toString()));
        assertEquals("""
                Erreur ligne 1, col 16 : type texte attendu, entier trouvé
                 1 | var x: texte = 1;
                   |                ^""", err().strip());
    }

    @Test
    void erreurDExecutionAvecExtrait(@TempDir Path dir) throws IOException {
        Path f = dir.resolve("div.plm");
        Files.writeString(f, "var z: entier = 0;\nafficher(10 / z);\n");
        assertEquals(1, exec("--arbre", f.toString()));
        assertEquals("""
                Erreur ligne 2, col 13 : division par zéro
                 2 | afficher(10 / z);
                   |             ^""", err().strip());
    }

    @Test
    void fichierIntrouvable() {
        assertEquals(2, exec("introuvable.plm"));
        assertTrue(err().contains("impossible de lire le fichier"));
    }

    @Test
    void usageSansArgument() {
        assertEquals(2, exec());
        assertTrue(err().startsWith("usage"));
    }

    @Test
    void optionInconnueOuDeuxFichiers() {
        assertEquals(2, exec("--rapide", "examples/fact.plm"));
        assertEquals(2, exec("a.plm", "b.plm"));
    }

    @Test
    void optionAst() {
        assertEquals(0, exec("--ast", "examples/fact.plm"));
        assertTrue(out().startsWith("fonction fact(n: entier): entier\n  si (<= n 1)\n    retour 1\n"), out());
    }

    @Test
    void optionBytecode() {
        assertEquals(0, exec("--bytecode", "examples/fact.plm"));
        assertTrue(out().contains("== fact (1 param., 1 emplacement(s) locaux) =="));
        assertTrue(out().contains("CALL"));
    }

    @Test
    void optionsArbreSansOptimEtTemps() {
        assertEquals(0, exec("--arbre", "--sans-optim", "--temps", "examples/fact.plm"));
        assertTrue(out().endsWith("fact(5) = 120\n"));
        assertTrue(err().startsWith("temps (arbre) : "));
    }

    @Test
    void avertissementsSurStderr(@TempDir Path dir) throws IOException {
        Path f = dir.resolve("w.plm");
        Files.writeString(f, "var x: entier = 1;\nafficher(2);");
        assertEquals(0, exec(f.toString()));
        assertEquals("2\n", out());
        assertTrue(err().contains("Avertissement ligne 1, col 1 : variable 'x' déclarée mais jamais lue\n"
                + " 1 | var x: entier = 1;\n   | ^"), err());
    }

    @Test
    void plusieursErreursSignaleesEnUneFois() {
        assertEquals(1, exec("examples/erreurs.plm"));
        assertEquals(12, err().strip().lines().count(), err()); // 4 erreurs × (message, ligne, caret)
    }

    /** Tous les exemples du dépôt donnent la même sortie avec les deux moteurs. */
    @ParameterizedTest
    @ValueSource(strings = {"fact", "premiers", "tri", "matrice", "mots", "palindromes", "cesar", "statistiques"})
    void exemplesIdentiquesSurLesDeuxMoteurs(String name) throws IOException {
        String src = Files.readString(Path.of("examples/" + name + ".plm"));
        Programs.Result vm = Programs.exec(src, Plume.Moteur.VM, true);
        assertNull(vm.error());
        assertFalse(vm.out().isEmpty());
        assertEquals(Programs.exec(src, Plume.Moteur.ARBRE, false), vm);
    }

    private String out() { return out.toString(StandardCharsets.UTF_8); }
}
