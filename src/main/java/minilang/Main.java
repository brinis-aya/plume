package minilang;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Point d'entrée : java -jar mini-langage.jar programme.ml */
public final class Main {

    private Main() { }

    public static void main(String[] args) {
        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        PrintStream err = new PrintStream(System.err, true, StandardCharsets.UTF_8);
        int code = execute(args, out, err);
        if (code != 0) System.exit(code);
    }

    /** Exécute le fichier donné ; renvoie le code de sortie (0 succès, 1 erreur du programme, 2 usage/fichier). */
    static int execute(String[] args, PrintStream out, PrintStream err) {
        if (args.length != 1) {
            err.println("usage : java -jar mini-langage.jar <fichier.ml>");
            return 2;
        }
        String source;
        try {
            source = Files.readString(Path.of(args[0]), StandardCharsets.UTF_8);
        } catch (IOException e) {
            err.println("impossible de lire le fichier : " + args[0]);
            return 2;
        }
        try {
            MiniLang.run(source, out);
            return 0;
        } catch (LangError e) {
            err.println(e.getMessage());
            return 1;
        }
    }
}
