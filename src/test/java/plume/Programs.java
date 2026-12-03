package plume;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Outils de test. Chaque programme est exécuté par les DEUX moteurs (interpréteur d'arbre et VM) :
 * leurs sorties et leurs erreurs doivent être identiques. Tous les tests de programmes sont donc
 * aussi des tests différentiels du compilateur bytecode.
 */
final class Programs {

    private Programs() { }

    /** Sortie produite avant l'éventuelle erreur, et message de l'erreur (null si aucune). */
    record Result(String out, String error) { }

    static Result exec(String source, Plume.Moteur moteur, boolean optimize) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        String error = null;
        try {
            Plume.run(source, new PrintStream(buf, true, StandardCharsets.UTF_8), moteur, optimize);
        } catch (LangError e) {
            error = e.getMessage();
        }
        return new Result(buf.toString(StandardCharsets.UTF_8), error);
    }

    private static Result both(String source) {
        Result arbre = exec(source, Plume.Moteur.ARBRE, true);
        Result vm = exec(source, Plume.Moteur.VM, true);
        assertEquals(arbre, vm, "l'interpréteur d'arbre et la VM divergent");
        return vm;
    }

    static String run(String source) {
        Result r = both(source);
        assertNull(r.error(), r.error());
        return r.out();
    }

    /** Message complet de l'erreur levée par le programme (analyse ou exécution). */
    static String error(String source) {
        Result r = both(source);
        assertNotNull(r.error(), "une erreur était attendue");
        return r.error();
    }
}
