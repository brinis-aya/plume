package plume.parser;

import plume.CompileErrors;
import plume.LangError;
import plume.ast.Expr;
import plume.ast.Stmt;
import plume.ast.Type;
import plume.lexer.Token;
import plume.lexer.TokenType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static plume.lexer.TokenType.*;

/**
 * Analyse syntaxique par descente récursive LL(1) : une méthode par règle de la grammaire (voir README).
 * Un seul token de prévision suffit à choisir chaque alternative.
 * Reprise sur erreur en « mode panique » : après une erreur, on saute jusqu'à une frontière
 * d'instruction (';', '}' ou mot-clé de début d'instruction) et on continue, pour signaler
 * toutes les erreurs du fichier en une fois.
 */
public final class Parser {

    /** Nom de la variable cachée qui garde la borne d'une boucle 'pour' ('$' est impossible dans un identifiant). */
    public static final String BORNE_POUR = "$fin";

    private final List<Token> tokens;
    private final List<LangError> errors = new ArrayList<>();
    private int current = 0;

    public Parser(List<Token> tokens) {
        this.tokens = tokens;
    }

    // programme = { fonction | instruction } FIN ;
    public List<Stmt> parse() {
        List<Stmt> program = new ArrayList<>();
        while (!check(FIN)) {
            int before = current;
            try {
                program.add(check(FONCTION) ? function() : statement());
            } catch (LangError e) {
                recover(e, before);
            }
        }
        CompileErrors.throwIfAny(errors);
        return program;
    }

    private void recover(LangError e, int before) {
        errors.add(e);
        while (!check(FIN)) {
            if (current > before && previous().type() == POINT_VIRGULE) return;
            switch (peek().type()) {
                case VAR, SI, TANTQUE, POUR, SORTIR, RETOUR, AFFICHER, FONCTION, ACC_D -> {
                    if (current > before) return;
                }
                default -> { }
            }
            advance(); // garantit la progression : jamais deux fois la même erreur au même endroit
        }
    }

    // fonction = "fonction" IDENT "(" [ param { "," param } ] ")" [ ":" type ] bloc ;
    private Stmt.Function function() {
        Token kw = advance();
        Token name = expect(IDENT, "nom de fonction");
        expect(PAR_G, "'('");
        List<Stmt.Function.Param> params = new ArrayList<>();
        if (!check(PAR_D)) {
            do {
                Token p = expect(IDENT, "nom de paramètre");
                expect(DEUX_POINTS, "':'");
                params.add(new Stmt.Function.Param(p.lexeme(), type(), p.line(), p.col()));
            } while (match(VIRGULE));
        }
        expect(PAR_D, "')'");
        Type ret = match(DEUX_POINTS) ? type() : Type.VIDE;
        return new Stmt.Function(name.lexeme(), params, ret, block(), kw.line(), kw.col());
    }

    // type = typeBase { "[" "]" } ;
    private Type type() {
        Type t = baseType();
        while (match(CROCHET_G)) {
            expect(CROCHET_D, "']'");
            t = new Type.Tableau(t);
        }
        return t;
    }

    // typeBase = "entier" | "booleen" | "texte" ;
    private Type baseType() {
        Token t = peek();
        Type type = switch (t.type()) {
            case ENTIER -> Type.ENTIER;
            case BOOLEEN -> Type.BOOLEEN;
            case TEXTE -> Type.TEXTE;
            default -> throw error(t, "type (entier, booleen, texte) attendu, " + t.describe() + " trouvé");
        };
        advance();
        return type;
    }

    // bloc = "{" { instruction } "}" ;
    private Stmt.Block block() {
        Token open = expect(ACC_G, "'{'");
        List<Stmt> stmts = new ArrayList<>();
        while (!check(ACC_D) && !check(FIN)) {
            int before = current;
            try {
                stmts.add(statement());
            } catch (LangError e) {
                recover(e, before);
            }
        }
        expect(ACC_D, "'}'");
        return new Stmt.Block(stmts, open.line(), open.col());
    }

    // instruction = declaration | si | tantque | pour | sortir | retour | afficher | bloc | instrExpr ;
    private Stmt statement() {
        return switch (peek().type()) {
            case VAR -> varDecl();
            case SI -> ifStmt();
            case TANTQUE -> whileStmt();
            case POUR -> forStmt();
            case SORTIR -> breakStmt();
            case RETOUR -> returnStmt();
            case AFFICHER -> printStmt();
            case ACC_G -> block();
            case FONCTION -> throw error(peek(), "une fonction ne peut être déclarée qu'au niveau global");
            default -> exprOrAssign();
        };
    }

    // declaration = "var" IDENT ":" type "=" expr ";" ;
    private Stmt varDecl() {
        Token kw = advance();
        Token name = expect(IDENT, "nom de variable");
        expect(DEUX_POINTS, "':'");
        Type type = type();
        expect(EGAL, "'='");
        Expr init = expression();
        expect(POINT_VIRGULE, "';'");
        return new Stmt.VarDecl(name.lexeme(), type, init, kw.line(), kw.col());
    }

    // si = "si" "(" expr ")" bloc [ "sinon" ( si | bloc ) ] ;
    private Stmt ifStmt() {
        Token kw = advance();
        expect(PAR_G, "'('");
        Expr cond = expression();
        expect(PAR_D, "')'");
        Stmt then = block();
        Stmt otherwise = null;
        if (match(SINON)) otherwise = check(SI) ? ifStmt() : block();
        return new Stmt.If(cond, then, otherwise, kw.line(), kw.col());
    }

    // tantque = "tantque" "(" expr ")" bloc ;
    private Stmt whileStmt() {
        Token kw = advance();
        expect(PAR_G, "'('");
        Expr cond = expression();
        expect(PAR_D, "')'");
        return new Stmt.While(cond, block(), kw.line(), kw.col());
    }

    /**
     * pour = "pour" IDENT "de" expr "jusqua" expr bloc ;
     * Sucre syntaxique, traduit ici en :
     * { var i: entier = debut; var $fin: entier = fin; tantque (i <= $fin) { bloc  i = i + 1; } }
     * La borne est évaluée une seule fois.
     */
    private Stmt forStmt() {
        Token kw = advance();
        Token var = expect(IDENT, "nom de variable");
        expect(DE, "'de'");
        Expr from = expression();
        expect(JUSQUA, "'jusqua'");
        Expr to = expression();
        Stmt.Block body = block();
        int l = kw.line(), c = kw.col();
        Expr i = new Expr.Variable(var.lexeme(), var.line(), var.col());
        Expr fin = new Expr.Variable(BORNE_POUR, to.line, to.col);
        Stmt step = new Stmt.Assign(i, new Expr.Binary(i, PLUS, new Expr.Literal(1L, l, c), var.line(), var.col()));
        Stmt loop = new Stmt.While(new Expr.Binary(i, INF_EGAL, fin, l, c),
                new Stmt.Block(List.of(body, step), body.line, body.col), l, c);
        return new Stmt.Block(List.of(
                new Stmt.VarDecl(var.lexeme(), Type.ENTIER, from, var.line(), var.col()),
                new Stmt.VarDecl(BORNE_POUR, Type.ENTIER, to, to.line, to.col),
                loop), l, c);
    }

    // sortir = "sortir" ";" ;
    private Stmt breakStmt() {
        Token kw = advance();
        expect(POINT_VIRGULE, "';'");
        return new Stmt.Break(kw.line(), kw.col());
    }

    // retour = "retour" [ expr ] ";" ;
    private Stmt returnStmt() {
        Token kw = advance();
        Expr value = check(POINT_VIRGULE) ? null : expression();
        expect(POINT_VIRGULE, "';'");
        return new Stmt.Return(value, kw.line(), kw.col());
    }

    // afficher = "afficher" "(" expr ")" ";" ;
    private Stmt printStmt() {
        Token kw = advance();
        expect(PAR_G, "'('");
        Expr e = expression();
        expect(PAR_D, "')'");
        expect(POINT_VIRGULE, "';'");
        return new Stmt.Print(e, kw.line(), kw.col());
    }

    // instrExpr = expr [ "=" expr ] ";"   (contrainte : à gauche de "=", une variable ou un accès t[i])
    private Stmt exprOrAssign() {
        Expr e = expression();
        if (match(EGAL)) {
            if (!(e instanceof Expr.Variable) && !(e instanceof Expr.Index)) {
                throw new LangError("cible d'affectation invalide", e.line, e.col);
            }
            Expr value = expression();
            expect(POINT_VIRGULE, "';'");
            return new Stmt.Assign(e, value);
        }
        expect(POINT_VIRGULE, "';'");
        return new Stmt.ExprStmt(e);
    }

    // ---- expressions, de la priorité la plus faible à la plus forte ----

    private Expr expression() { return or(); }

    private Expr or() { return binaryLevel(this::and, OU); }

    private Expr and() { return binaryLevel(this::equality, ET); }

    private Expr equality() { return binaryLevel(this::comparison, EGAL_EGAL, DIFF); }

    private Expr comparison() { return binaryLevel(this::sum, INF, INF_EGAL, SUP, SUP_EGAL); }

    private Expr sum() { return binaryLevel(this::product, PLUS, MOINS); }

    private Expr product() { return binaryLevel(this::unary, ETOILE, SLASH, MODULO); }

    /** niveau = suivant { op suivant } : associativité à gauche. */
    private Expr binaryLevel(Supplier<Expr> next, TokenType... ops) {
        Expr left = next.get();
        while (matchAny(ops)) {
            Token op = previous();
            left = new Expr.Binary(left, op.type(), next.get(), op.line(), op.col());
        }
        return left;
    }

    // unaire = ( "!" | "-" ) unaire | postfixe ;
    private Expr unary() {
        if (matchAny(NON, MOINS)) {
            Token op = previous();
            return new Expr.Unary(op.type(), unary(), op.line(), op.col());
        }
        return postfix();
    }

    // postfixe = primaire { "[" expr "]" } ;
    private Expr postfix() {
        Expr e = primary();
        while (match(CROCHET_G)) {
            Token open = previous();
            Expr index = expression();
            expect(CROCHET_D, "']'");
            e = new Expr.Index(e, index, open.line(), open.col());
        }
        return e;
    }

    // primaire = ENTIER_LIT | TEXTE_LIT | "vrai" | "faux" | IDENT [ "(" [ args ] ")" ] | "(" expr ")"
    //          | "[" expr { "," expr } "]" | "nouveau" typeBase "[" expr "]" { "[" "]" } ;
    private Expr primary() {
        Token t = advance();
        switch (t.type()) {
            case ENTIER_LIT, TEXTE_LIT:
                return new Expr.Literal(t.value(), t.line(), t.col());
            case VRAI:
                return new Expr.Literal(true, t.line(), t.col());
            case FAUX:
                return new Expr.Literal(false, t.line(), t.col());
            case IDENT:
                if (!match(PAR_G)) return new Expr.Variable(t.lexeme(), t.line(), t.col());
                List<Expr> args = new ArrayList<>();
                if (!check(PAR_D)) {
                    do args.add(expression()); while (match(VIRGULE));
                }
                expect(PAR_D, "')'");
                return new Expr.Call(t.lexeme(), args, t.line(), t.col());
            case PAR_G:
                Expr e = expression();
                expect(PAR_D, "')'");
                return e;
            case CROCHET_G:
                if (check(CROCHET_D)) throw error(t, "tableau vide : utilisez 'nouveau type[taille]'");
                List<Expr> elements = new ArrayList<>();
                do elements.add(expression()); while (match(VIRGULE));
                expect(CROCHET_D, "']'");
                return new Expr.ArrayLit(elements, t.line(), t.col());
            case NOUVEAU:
                Type element = baseType();
                expect(CROCHET_G, "'['");
                Expr size = expression();
                expect(CROCHET_D, "']'");
                while (match(CROCHET_G)) { // nouveau entier[3][] : 3 tableaux d'entiers
                    expect(CROCHET_D, "']'");
                    element = new Type.Tableau(element);
                }
                return new Expr.NewArray(element, size, t.line(), t.col());
            default:
                throw error(t, "expression attendue, " + t.describe() + " trouvé");
        }
    }

    // ---- outils ----

    private Token expect(TokenType type, String what) {
        if (check(type)) return advance();
        throw error(peek(), what + " attendu, " + peek().describe() + " trouvé");
    }

    private boolean matchAny(TokenType... types) {
        for (TokenType t : types) if (match(t)) return true;
        return false;
    }

    private boolean match(TokenType type) {
        if (!check(type)) return false;
        advance();
        return true;
    }

    private boolean check(TokenType type) { return peek().type() == type; }

    private Token advance() {
        Token t = peek();
        if (t.type() != FIN) current++;
        return t;
    }

    private Token peek() { return tokens.get(current); }

    private Token previous() { return tokens.get(current - 1); }

    private static LangError error(Token t, String msg) { return new LangError(msg, t.line(), t.col()); }
}
