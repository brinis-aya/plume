package minilang.lexer;

/** Unité lexicale : type, texte source, valeur éventuelle (entier ou texte) et position. */
public record Token(TokenType type, String lexeme, Object value, int line, int col) {

    /** Description lisible pour les messages d'erreur. */
    public String describe() {
        return type == TokenType.FIN ? "fin de fichier" : "'" + lexeme + "'";
    }
}
