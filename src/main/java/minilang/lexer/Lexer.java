package minilang.lexer;

import minilang.LangError;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static minilang.lexer.TokenType.*;

/**
 * Analyse lexicale : un automate fini écrit à la main qui découpe le texte source en tokens.
 * Chaque état correspond à une méthode (nombre, identifiant, chaîne, symbole).
 */
public final class Lexer {

    private static final Map<String, TokenType> MOTS_CLES = Map.ofEntries(
            Map.entry("fonction", FONCTION), Map.entry("var", VAR),
            Map.entry("si", SI), Map.entry("sinon", SINON),
            Map.entry("tantque", TANTQUE), Map.entry("retour", RETOUR),
            Map.entry("afficher", AFFICHER), Map.entry("vrai", VRAI), Map.entry("faux", FAUX),
            Map.entry("entier", ENTIER), Map.entry("booleen", BOOLEEN), Map.entry("texte", TEXTE));

    private final String src;
    private final List<Token> tokens = new ArrayList<>();
    private int pos = 0;
    private int line = 1;
    private int col = 1;
    // position du début du token courant
    private int start, startLine, startCol;

    public Lexer(String src) {
        this.src = src;
    }

    public List<Token> tokenize() {
        while (true) {
            skipBlanksAndComments();
            start = pos;
            startLine = line;
            startCol = col;
            if (atEnd()) {
                tokens.add(new Token(FIN, "", null, line, col));
                return tokens;
            }
            char c = advance();
            if (isDigit(c)) number();
            else if (Character.isLetter(c) || c == '_') identifier();
            else if (c == '"') string();
            else symbol(c);
        }
    }

    private void skipBlanksAndComments() {
        while (!atEnd()) {
            char c = peek();
            if (Character.isWhitespace(c)) {
                advance();
            } else if (c == '/' && pos + 1 < src.length() && src.charAt(pos + 1) == '/') {
                while (!atEnd() && peek() != '\n') advance();
            } else {
                return;
            }
        }
    }

    private void number() {
        while (!atEnd() && isDigit(peek())) advance();
        String text = src.substring(start, pos);
        try {
            add(ENTIER_LIT, Long.parseLong(text));
        } catch (NumberFormatException e) {
            throw error("entier trop grand : " + text);
        }
    }

    private void identifier() {
        while (!atEnd() && (Character.isLetterOrDigit(peek()) || peek() == '_')) advance();
        add(MOTS_CLES.getOrDefault(src.substring(start, pos), IDENT), null);
    }

    private void string() {
        StringBuilder sb = new StringBuilder();
        while (true) {
            if (atEnd() || peek() == '\n') throw error("chaîne non terminée");
            char c = advance();
            if (c == '"') break;
            if (c == '\\') {
                if (atEnd()) throw error("chaîne non terminée");
                char e = advance();
                switch (e) {
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    default -> throw error("séquence d'échappement inconnue : \\" + e);
                }
            } else {
                sb.append(c);
            }
        }
        add(TEXTE_LIT, sb.toString());
    }

    private void symbol(char c) {
        TokenType type = switch (c) {
            case '(' -> PAR_G;
            case ')' -> PAR_D;
            case '{' -> ACC_G;
            case '}' -> ACC_D;
            case ',' -> VIRGULE;
            case ';' -> POINT_VIRGULE;
            case ':' -> DEUX_POINTS;
            case '+' -> PLUS;
            case '-' -> MOINS;
            case '*' -> ETOILE;
            case '/' -> SLASH;
            case '%' -> MODULO;
            case '=' -> match('=') ? EGAL_EGAL : EGAL;
            case '!' -> match('=') ? DIFF : NON;
            case '<' -> match('=') ? INF_EGAL : INF;
            case '>' -> match('=') ? SUP_EGAL : SUP;
            case '&' -> { if (match('&')) yield ET; throw error("'&&' attendu"); }
            case '|' -> { if (match('|')) yield OU; throw error("'||' attendu"); }
            default -> throw error("caractère inattendu '" + c + "'");
        };
        add(type, null);
    }

    private void add(TokenType type, Object value) {
        tokens.add(new Token(type, src.substring(start, pos), value, startLine, startCol));
    }

    private LangError error(String msg) {
        return new LangError(msg, startLine, startCol);
    }

    private boolean match(char expected) {
        if (atEnd() || peek() != expected) return false;
        advance();
        return true;
    }

    private char advance() {
        char c = src.charAt(pos++);
        if (c == '\n') {
            line++;
            col = 1;
        } else {
            col++;
        }
        return c;
    }

    private char peek() { return src.charAt(pos); }
    private boolean atEnd() { return pos >= src.length(); }
    private static boolean isDigit(char c) { return c >= '0' && c <= '9'; }
}
