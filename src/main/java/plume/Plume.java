package plume;

import plume.ast.Stmt;
import plume.interp.Interpreter;
import plume.lexer.Lexer;
import plume.optim.ConstantFolder;
import plume.parser.Parser;
import plume.semantique.TypeChecker;
import plume.vm.Compiler;
import plume.vm.VM;

import java.io.PrintStream;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Façade : enchaîne les étapes
 * source → tokens → AST → vérification → optimisation → (interpréteur d'arbre | bytecode + VM).
 */
public final class Plume {

    /** Les deux moteurs d'exécution, qui doivent produire exactement la même sortie. */
    public enum Moteur { ARBRE, VM }

    /** Résultat de la compilation : programme vérifié et éventuellement optimisé, et avertissements. */
    public record Compilation(List<Stmt> program, List<Avertissement> warnings) { }

    /** Pile de 512 Mo pour l'interpréteur d'arbre : MAX_APPELS appels imbriqués y tiennent largement. */
    private static final long PILE_ARBRE = 512L * 1024 * 1024;

    private Plume() { }

    public static Compilation compile(String source, boolean optimize) {
        List<Stmt> program = new Parser(new Lexer(source).tokenize()).parse();
        List<Avertissement> warnings = new TypeChecker().check(program);
        return new Compilation(optimize ? new ConstantFolder().fold(program) : program, warnings);
    }

    public static Compilation compile(String source) { return compile(source, true); }

    public static void run(String source, PrintStream out) { run(source, out, Moteur.VM, true); }

    public static void run(String source, PrintStream out, Moteur moteur, boolean optimize) {
        execute(compile(source, optimize).program(), out, moteur);
    }

    public static void execute(List<Stmt> program, PrintStream out, Moteur moteur) {
        if (moteur == Moteur.VM) {
            new VM(out).run(new Compiler().compile(program));
            return;
        }
        // l'interpréteur d'arbre est récursif : on lui donne un fil d'exécution à grande pile
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread t = new Thread(null, () -> {
            try {
                new Interpreter(out).run(program);
            } catch (Throwable e) {
                failure.set(e);
            }
        }, "plume-arbre", PILE_ARBRE);
        t.start();
        try {
            t.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
        if (failure.get() instanceof RuntimeException e) throw e;
        if (failure.get() instanceof Error e) throw e;
    }
}
