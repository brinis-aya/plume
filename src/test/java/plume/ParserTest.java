package plume;

import plume.ast.AstPrinter;
import plume.ast.Stmt;
import plume.ast.Type;
import plume.lexer.Lexer;
import plume.parser.Parser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ParserTest {

    private static List<Stmt> parse(String src) {
        return new Parser(new Lexer(src).tokenize()).parse();
    }

    /** Analyse une expression seule et la renvoie en notation préfixée. */
    private static String expr(String src) {
        Stmt.ExprStmt s = (Stmt.ExprStmt) parse(src + ";").get(0);
        return new AstPrinter().print(s.expr);
    }

    private static String parseError(String src) {
        return assertThrows(LangError.class, () -> parse(src)).getMessage();
    }

    @ParameterizedTest(name = "{0}  =>  {1}")
    @CsvSource(delimiterString = "=>", value = {
            "1 + 2 * 3            => (+ 1 (* 2 3))",
            "(1 + 2) * 3          => (* (+ 1 2) 3)",
            "10 - 4 - 3           => (- (- 10 4) 3)",
            "8 / 2 % 3            => (% (/ 8 2) 3)",
            "a || b && c          => (|| a (&& b c))",
            "a == b || c != d     => (|| (== a b) (!= c d))",
            "1 + 2 < 3 * 4        => (< (+ 1 2) (* 3 4))",
            "x <= 1 == vrai       => (== (<= x 1) vrai)",
            "!a && -x > 2         => (&& (! a) (> (- x) 2))",
            "--x                  => (- (- x))",
            "f(1, g(x), \"t\")    => (appel f 1 (appel g x) \"t\")",
            "h()                  => (appel h)",
            "faux                 => faux"})
    void prioritesEtAssociativite(String src, String expected) {
        assertEquals(expected, expr(src));
    }

    @Test
    void fonctionAvecParametresEtType() {
        Stmt.Function f = (Stmt.Function) parse("fonction add(a: entier, b: texte): booleen { retour vrai; }").get(0);
        assertEquals("add", f.name);
        assertEquals(2, f.params.size());
        assertEquals(Type.TEXTE, f.params.get(1).type());
        assertEquals(Type.BOOLEEN, f.returnType);
        assertInstanceOf(Stmt.Return.class, f.body.stmts.get(0));
    }

    @Test
    void fonctionSansTypeDeRetourEstVide() {
        Stmt.Function f = (Stmt.Function) parse("fonction p() { afficher(1); }").get(0);
        assertEquals(Type.VIDE, f.returnType);
        assertTrue(f.params.isEmpty());
    }

    @Test
    void siSinonSiSinon() {
        Stmt.If s = (Stmt.If) parse("si (a) { } sinon si (b) { x = 1; } sinon { retour; }").get(0);
        Stmt.If inner = assertInstanceOf(Stmt.If.class, s.otherwise);
        assertInstanceOf(Stmt.Block.class, inner.otherwise);
    }

    @Test
    void instructionsDeBase() {
        List<Stmt> p = parse("var x: entier = 1; x = x + 1; tantque (x < 3) { x = x + 1; } afficher(x); { f(); }");
        assertInstanceOf(Stmt.VarDecl.class, p.get(0));
        assertInstanceOf(Stmt.Assign.class, p.get(1));
        assertInstanceOf(Stmt.While.class, p.get(2));
        assertInstanceOf(Stmt.Print.class, p.get(3));
        assertInstanceOf(Stmt.ExprStmt.class, ((Stmt.Block) p.get(4)).stmts.get(0));
    }

    @Test
    void pointVirguleManquant() {
        assertEquals("Erreur ligne 2, col 1 : ';' attendu, 'afficher' trouvé",
                parseError("var x: entier = 1\nafficher(x);"));
    }

    @Test
    void parentheseFermanteManquante() {
        assertEquals("Erreur ligne 1, col 16 : ')' attendu, fin de fichier trouvé", parseError("afficher((1 + 2"));
    }

    @Test
    void typeInconnu() {
        assertEquals("Erreur ligne 1, col 8 : type (entier, booleen, texte) attendu, 'reel' trouvé",
                parseError("var x: reel = 1;"));
    }

    @Test
    void expressionAttendue() {
        assertEquals("Erreur ligne 1, col 17 : expression attendue, ';' trouvé", parseError("var x: entier = ;"));
    }

    @Test
    void cibleAffectationInvalide() {
        assertEquals("Erreur ligne 1, col 1 : cible d'affectation invalide", parseError("1 + 2 = 3;"));
    }

    @Test
    void fonctionImbriqueeInterdite() {
        assertTrue(parseError("fonction f() { fonction g() { } }")
                .startsWith("Erreur ligne 1, col 16 : une fonction ne peut être déclarée qu'au niveau global"));
    }

    @Test
    void accoladeNonFermee() {
        assertEquals("Erreur ligne 1, col 15 : '}' attendu, fin de fichier trouvé", parseError("si (vrai) { 1;"));
    }
}
