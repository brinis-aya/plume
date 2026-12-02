package minilang;

import minilang.ast.Stmt;
import minilang.interp.Interpreter;
import minilang.lexer.Lexer;
import minilang.optim.ConstantFolder;
import minilang.parser.Parser;
import minilang.semantique.TypeChecker;

import java.io.PrintStream;
import java.util.List;

/** Façade : enchaîne les étapes source → tokens → AST → vérification → optimisation → exécution. */
public final class MiniLang {

    private MiniLang() { }

    /** Analyse et vérifie un programme sans l'exécuter. */
    public static List<Stmt> compile(String source) {
        List<Stmt> program = new Parser(new Lexer(source).tokenize()).parse();
        new TypeChecker().check(program);
        return new ConstantFolder().fold(program);
    }

    public static void run(String source, PrintStream out) {
        new Interpreter(out).run(compile(source));
    }
}
