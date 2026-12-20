package plume.vm;

/** Jeu d'instructions de la machine virtuelle à pile. operands = nombre d'entiers qui suivent l'instruction. */
public enum OpCode {
    CONST(1),          // empile constantes[k]
    LOAD_LOCAL(1),     // empile locales[slot]
    STORE_LOCAL(1),    // dépile dans locales[slot]
    LOAD_GLOBAL(1),
    STORE_GLOBAL(1),
    ADD(0), SUB(0), MUL(0), DIV(0), MOD(0), NEG(0), NOT(0),
    EQ(0), NE(0), LT(0), LE(0), GT(0), GE(0),
    JUMP(1),               // ip = adresse
    JUMP_IF_FALSE(1),      // dépile ; saute si faux
    JUMP_IF_FALSE_KEEP(1), // saute si faux sans dépiler (&&)
    JUMP_IF_TRUE_KEEP(1),  // saute si vrai sans dépiler (||)
    POP(0),
    CALL(1),          // appelle fonctions[k] ; les arguments sont sur la pile
    RETURN(0),        // dépile la valeur de retour
    RETURN_VOID(0),
    PRINT(0),
    ARRAY(1),         // dépile n éléments, empile un tableau
    NEW_ARRAY(1),     // dépile la taille, empile un tableau rempli de constantes[k]
    INDEX_GET(0),     // dépile indice, tableau ; empile tableau[indice]
    INDEX_SET(0),     // dépile valeur, indice, tableau
    LEN(0),           // dépile un tableau ou un texte, empile sa taille
    BUILTIN(1);       // appelle Builtins.ALL[k] sur ses n arguments, empile le résultat

    public final int operands;

    OpCode(int operands) {
        this.operands = operands;
    }

    private static final OpCode[] VALUES = values();

    public static OpCode of(int code) { return VALUES[code]; }
}
