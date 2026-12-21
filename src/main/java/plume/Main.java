package plume;

import plume.ast.AstPrinter;
import plume.vm.Compiler;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Point d'entrée : java -jar plume.jar [options] programme.plm */
public final class Main {

    static final String USAGE = """
            usage : java -jar plume.jar [options] <fichier.plm>
              --arbre       exécute avec l'interpréteur d'arbre (par défaut : machine virtuelle)
              --ast         affiche l'arbre syntaxique au lieu d'exécuter
              --bytecode    affiche le bytecode désassemblé au lieu d'exécuter
              --sans-optim  désactive le pliage de constantes
              --temps       affiche le temps d'exécution sur la sortie d'erreur""";

    private Main() { }

    public static void main(String[] args) {
        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        PrintStream err = new PrintStream(System.err, true, StandardCharsets.UTF_8);
        int code = execute(args, out, err);
        if (code != 0) System.exit(code);
    }

    /** Renvoie le code de sortie : 0 succès, 1 erreur du programme, 2 usage ou fichier illisible. */
    static int execute(String[] args, PrintStream out, PrintStream err) {
        boolean arbre = false, ast = false, bytecode = false, optim = true, temps = false;
        String file = null;
        for (String a : args) {
            switch (a) {
                case "--arbre" -> arbre = true;
                case "--ast" -> ast = true;
                case "--bytecode" -> bytecode = true;
                case "--sans-optim" -> optim = false;
                case "--temps" -> temps = true;
                default -> {
                    if (a.startsWith("--") || file != null) {
                        err.println(USAGE);
                        return 2;
                    }
                    file = a;
                }
            }
        }
        if (file == null) {
            err.println(USAGE);
            return 2;
        }
        String source;
        try {
            source = Files.readString(Path.of(file), StandardCharsets.UTF_8);
        } catch (IOException e) {
            err.println("impossible de lire le fichier : " + file);
            return 2;
        }
        try {
            Plume.Compilation c = Plume.compile(source, optim);
            c.warnings().forEach(w -> err.println(w + LangError.extrait(source, w.line(), w.col())));
            if (ast) {
                out.print(new AstPrinter().print(c.program()));
            } else if (bytecode) {
                out.print(new Compiler().compile(c.program()).disassemble());
            } else {
                long t0 = System.nanoTime();
                Plume.execute(c.program(), out, arbre ? Plume.Moteur.ARBRE : Plume.Moteur.VM);
                if (temps) err.printf("temps (%s) : %d ms%n", arbre ? "arbre" : "vm", (System.nanoTime() - t0) / 1_000_000);
            }
            return 0;
        } catch (LangError e) {
            err.println(e.render(source));
            return 1;
        }
    }
}
