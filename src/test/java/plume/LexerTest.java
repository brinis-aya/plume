package plume;

import plume.lexer.Lexer;
import plume.lexer.Token;
import plume.lexer.TokenType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static plume.lexer.TokenType.*;
import static org.junit.jupiter.api.Assertions.*;

class LexerTest {

    private static List<TokenType> types(String src) {
        return new Lexer(src).tokenize().stream().map(Token::type).toList();
    }

    private static String lexError(String src) {
        return assertThrows(LangError.class, () -> new Lexer(src).tokenize()).getMessage();
    }

    @Test
    void sourceVideDonneSeulementFin() {
        assertEquals(List.of(FIN), types(""));
    }

    @Test
    void motsClesEtIdentifiants() {
        assertEquals(List.of(FONCTION, VAR, SI, SINON, TANTQUE, RETOUR, AFFICHER, VRAI, FAUX,
                        ENTIER, BOOLEEN, TEXTE, IDENT, IDENT, FIN),
                types("fonction var si sinon tantque retour afficher vrai faux entier booleen texte x _total2"));
    }

    @Test
    void unMotCleEnPrefixeResteUnIdentifiant() {
        assertEquals(List.of(IDENT, IDENT, FIN), types("sinonx variable"));
    }

    @ParameterizedTest
    @CsvSource({
            "'==', EGAL_EGAL", "'!=', DIFF", "'<=', INF_EGAL", "'>=', SUP_EGAL", "'&&', ET", "'||', OU",
            "'=', EGAL", "'!', NON", "'<', INF", "'>', SUP", "'%', MODULO", "'/', SLASH"})
    void operateurs(String src, TokenType expected) {
        assertEquals(List.of(expected, FIN), types(src));
    }

    @Test
    void ponctuation() {
        assertEquals(List.of(PAR_G, PAR_D, ACC_G, ACC_D, VIRGULE, POINT_VIRGULE, DEUX_POINTS, PLUS, MOINS, ETOILE, FIN),
                types("(){},;:+-*"));
    }

    @Test
    void entierAvecSaValeur() {
        Token t = new Lexer("42").tokenize().get(0);
        assertEquals(ENTIER_LIT, t.type());
        assertEquals(42L, t.value());
    }

    @Test
    void chaineAvecEchappements() {
        Token t = new Lexer("\"a\\\"b\\n\\t\\\\\"").tokenize().get(0);
        assertEquals(TEXTE_LIT, t.type());
        assertEquals("a\"b\n\t\\", t.value());
    }

    @Test
    void commentairesIgnores() {
        assertEquals(List.of(VAR, IDENT, FIN), types("// commentaire\nvar // fin de ligne\n x // dernier"));
    }

    @Test
    void positionsLigneEtColonne() {
        List<Token> t = new Lexer("var x\n  = 12;").tokenize();
        assertEquals(1, t.get(1).line());
        assertEquals(5, t.get(1).col());
        assertEquals(2, t.get(2).line());
        assertEquals(3, t.get(2).col());
        assertEquals(5, t.get(3).col());
    }

    @Test
    void caractereInattendu() {
        assertEquals("Erreur ligne 2, col 3 : caractère inattendu '@'", lexError("x\n  @"));
    }

    @Test
    void chaineNonTerminee() {
        assertEquals("Erreur ligne 1, col 5 : chaîne non terminée", lexError("x = \"abc"));
        // reprise : l'analyse continue après l'erreur et trouve la seconde chaîne non terminée
        assertEquals("Erreur ligne 1, col 1 : chaîne non terminée\nErreur ligne 2, col 4 : chaîne non terminée",
                lexError("\"abc\ndef\""));
    }

    @Test
    void plusieursErreursLexicalesEnUnePasse() {
        CompileErrors e = assertThrows(CompileErrors.class, () -> new Lexer("@ x # y $").tokenize());
        assertEquals(3, e.errors().size());
        assertEquals(List.of(1, 5, 9), e.errors().stream().map(LangError::col).toList());
    }

    @Test
    void nouveauxSymbolesEtMotsCles() {
        assertEquals(List.of(POUR, IDENT, DE, ENTIER_LIT, JUSQUA, ENTIER_LIT, SORTIR, NOUVEAU, CROCHET_G, CROCHET_D, FIN),
                types("pour i de 1 jusqua 3 sortir nouveau []"));
    }

    @Test
    void echappementInconnu() {
        assertTrue(lexError("\"\\q\"").endsWith("séquence d'échappement inconnue : \\q"));
    }

    @Test
    void etOuSimplesRefuses() {
        assertTrue(lexError("a & b").endsWith("'&&' attendu"));
        assertTrue(lexError("a | b").endsWith("'||' attendu"));
    }

    @Test
    void entierTropGrand() {
        assertTrue(lexError("99999999999999999999").contains("entier trop grand"));
    }
}
