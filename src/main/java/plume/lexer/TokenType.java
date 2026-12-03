package plume.lexer;

public enum TokenType {
    // littéraux et identifiants
    ENTIER_LIT, TEXTE_LIT, IDENT,
    // mots-clés
    FONCTION, VAR, SI, SINON, TANTQUE, POUR, DE, JUSQUA, SORTIR, RETOUR, AFFICHER, NOUVEAU,
    VRAI, FAUX, ENTIER, BOOLEEN, TEXTE,
    // ponctuation
    PAR_G, PAR_D, ACC_G, ACC_D, CROCHET_G, CROCHET_D, VIRGULE, POINT_VIRGULE, DEUX_POINTS,
    // opérateurs
    PLUS, MOINS, ETOILE, SLASH, MODULO,
    EGAL, EGAL_EGAL, DIFF, NON, INF, INF_EGAL, SUP, SUP_EGAL, ET, OU,
    FIN
}
