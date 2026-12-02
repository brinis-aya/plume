package minilang;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
        assertEquals(0, exec("examples/fact.ml"));
        assertTrue(out.toString(StandardCharsets.UTF_8).endsWith("fact(5) = 120\n"));
    }

    @Test
    void erreurDuProgrammeSurStderr(@TempDir Path dir) throws IOException {
        Path f = dir.resolve("faux.ml");
        Files.writeString(f, "var x: texte = 1;");
        assertEquals(1, exec(f.toString()));
        assertEquals("Erreur ligne 1, col 16 : type texte attendu, entier trouvé", err().strip());
    }

    @Test
    void fichierIntrouvable() {
        assertEquals(2, exec("introuvable.ml"));
        assertTrue(err().contains("impossible de lire le fichier"));
    }

    @Test
    void usageSansArgument() {
        assertEquals(2, exec());
        assertTrue(err().startsWith("usage"));
    }
}
