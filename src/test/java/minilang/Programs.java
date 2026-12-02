package minilang;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertThrows;

/** Outils de test : exécuter un programme et récupérer sa sortie, ou son erreur. */
final class Programs {

    private Programs() { }

    static String run(String source) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        MiniLang.run(source, new PrintStream(buf, true, StandardCharsets.UTF_8));
        return buf.toString(StandardCharsets.UTF_8);
    }

    /** Message complet de l'erreur levée par le programme (analyse ou exécution). */
    static String error(String source) {
        return assertThrows(LangError.class, () -> run(source)).getMessage();
    }
}
