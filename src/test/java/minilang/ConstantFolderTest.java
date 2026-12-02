package minilang;

import minilang.ast.AstPrinter;
import minilang.ast.Expr;
import minilang.ast.Stmt;
import minilang.lexer.Lexer;
import minilang.optim.ConstantFolder;
import minilang.parser.Parser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConstantFolderTest {

    private final ConstantFolder folder = new ConstantFolder();

    private List<Stmt> fold(String src) {
        return folder.fold(new Parser(new Lexer(src).tokenize()).parse());
    }

    private String foldedExpr(String expr) {
        Stmt.Print p = (Stmt.Print) fold("afficher(" + expr + ");").get(0);
        return new AstPrinter().print(p.expr);
    }

    @Test
    void plieLesOperationsArithmetiques() {
        assertEquals("6", foldedExpr("2 * 3"));
        assertEquals("14", foldedExpr("2 + 3 * 4"));
        assertEquals("-5", foldedExpr("-(2 + 3)"));
    }

    @Test
    void plieSeulementLesSousExpressionsConstantes() {
        assertEquals("(+ x 6)", foldedExpr("x + 2 * 3"));
        assertEquals("(appel f 7)", foldedExpr("f(3 + 4)"));
    }

    @Test
    void plieLogiqueComparaisonEtTexte() {
        assertEquals("vrai", foldedExpr("1 < 2 && !faux"));
        assertEquals("\"n=3\"", foldedExpr("\"n=\" + 3"));
    }

    @Test
    void neFoldPasUneDivisionParZero() {
        assertEquals("(/ 1 0)", foldedExpr("1 / 0"));
    }

    @Test
    void eliminationDuCodeMort() {
        List<Stmt> p = fold("si (1 > 2) { afficher(1); } tantque (faux) { afficher(2); } si (vrai) { afficher(3); } sinon { afficher(4); }");
        assertTrue(((Stmt.Block) p.get(0)).stmts.isEmpty());
        assertTrue(((Stmt.Block) p.get(1)).stmts.isEmpty());
        Stmt.Print kept = (Stmt.Print) ((Stmt.Block) p.get(2)).stmts.get(0);
        assertEquals(3L, ((Expr.Literal) kept.expr).value);
        assertEquals(4, folder.foldedCount());
    }

    @Test
    void brancheSinonConserveeQuandConditionFausse() {
        Stmt.Block b = (Stmt.Block) fold("si (faux) { afficher(1); } sinon { afficher(2); }").get(0);
        assertEquals(1, b.stmts.size());
    }

    @Test
    void parcourtFonctionsEtToutesLesInstructions() {
        List<Stmt> p = fold("""
                fonction f(n: entier): entier { var a: entier = 1 + 1; n = 2 * 2; tantque (n < 1 + 1) { n = n + 1; }
                  si (n > 0) { retour n; } f(0 + 1); retour; }
                """);
        Stmt.Function f = (Stmt.Function) p.get(0);
        Stmt.VarDecl a = (Stmt.VarDecl) f.body.stmts.get(0);
        assertEquals(2L, ((Expr.Literal) a.init).value);
    }

    @Test
    void lePliageNeChangePasLaSortie() {
        assertEquals("21\nvrai\n", Programs.run("var x: entier = 3; afficher(x * (2 + 5)); afficher(!(1 > 2) || x == 0);"));
    }
}
