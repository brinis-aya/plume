package minilang.semantique;

import minilang.LangError;
import minilang.ast.Expr;
import minilang.ast.Stmt;
import minilang.ast.Type;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static minilang.ast.Type.*;

/**
 * Analyse sémantique : typage statique et résolution des portées, avant toute exécution.
 * Un programme qui passe cette étape ne peut plus avoir d'erreur de type à l'exécution.
 */
public final class TypeChecker implements Expr.Visitor<Type>, Stmt.Visitor<Void> {

    private final Map<String, Stmt.Function> functions = new HashMap<>();
    private SymbolTable<Type> symbols = new SymbolTable<>();
    private Stmt.Function current; // fonction en cours de vérification, null au niveau global

    public void check(List<Stmt> program) {
        // 1re passe : les signatures, pour permettre la récursivité (même croisée)
        for (Stmt s : program) {
            if (s instanceof Stmt.Function f && functions.putIfAbsent(f.name, f) != null) {
                throw new LangError("fonction '" + f.name + "' déjà définie", f.line, f.col);
            }
        }
        for (Stmt s : program) s.accept(this);
    }

    // ---------- instructions ----------

    @Override
    public Void visitFunction(Stmt.Function f) {
        SymbolTable<Type> saved = symbols;
        // la fonction voit les globales déclarées avant elle, puis ses paramètres
        symbols = new SymbolTable<>(new HashMap<>(saved.globals()));
        symbols.enter();
        current = f;
        for (Stmt.Function.Param p : f.params) {
            if (!symbols.declare(p.name(), p.type())) {
                throw new LangError("paramètre '" + p.name() + "' déjà déclaré", p.line(), p.col());
            }
        }
        f.body.accept(this);
        if (f.returnType != VIDE && !alwaysReturns(f.body)) {
            throw new LangError("la fonction '" + f.name + "' doit retourner une valeur de type " + f.returnType
                    + " dans tous les cas", f.line, f.col);
        }
        current = null;
        symbols = saved;
        return null;
    }

    @Override
    public Void visitVarDecl(Stmt.VarDecl s) {
        expect(s.type, s.init);
        if (!symbols.declare(s.name, s.type)) {
            throw new LangError("variable '" + s.name + "' déjà déclarée dans cette portée", s.line, s.col);
        }
        return null;
    }

    @Override
    public Void visitAssign(Stmt.Assign s) {
        Type t = symbols.lookup(s.name);
        if (t == null) throw new LangError("variable '" + s.name + "' non déclarée", s.line, s.col);
        expect(t, s.value);
        return null;
    }

    @Override
    public Void visitIf(Stmt.If s) {
        expect(BOOLEEN, s.cond);
        s.then.accept(this);
        if (s.otherwise != null) s.otherwise.accept(this);
        return null;
    }

    @Override
    public Void visitWhile(Stmt.While s) {
        expect(BOOLEEN, s.cond);
        s.body.accept(this);
        return null;
    }

    @Override
    public Void visitBlock(Stmt.Block s) {
        symbols.enter();
        for (Stmt st : s.stmts) st.accept(this);
        symbols.exit();
        return null;
    }

    @Override
    public Void visitPrint(Stmt.Print s) {
        if (type(s.expr) == VIDE) throw new LangError("impossible d'afficher une valeur vide", s.expr.line, s.expr.col);
        return null;
    }

    @Override
    public Void visitReturn(Stmt.Return s) {
        if (current == null) throw new LangError("'retour' en dehors d'une fonction", s.line, s.col);
        if (s.value == null) {
            if (current.returnType != VIDE) {
                throw new LangError("valeur de type " + current.returnType + " attendue après 'retour'", s.line, s.col);
            }
        } else if (current.returnType == VIDE) {
            throw new LangError("la fonction '" + current.name + "' ne retourne pas de valeur", s.value.line, s.value.col);
        } else {
            expect(current.returnType, s.value);
        }
        return null;
    }

    @Override
    public Void visitExprStmt(Stmt.ExprStmt s) {
        type(s.expr);
        return null;
    }

    // ---------- expressions ----------

    @Override
    public Type visitLiteral(Expr.Literal e) { return Type.of(e.value); }

    @Override
    public Type visitVariable(Expr.Variable e) {
        Type t = symbols.lookup(e.name);
        if (t == null) throw new LangError("variable '" + e.name + "' non déclarée", e.line, e.col);
        return t;
    }

    @Override
    public Type visitUnary(Expr.Unary e) {
        return switch (e.op) {
            case NON -> expect(BOOLEEN, e.right);
            default -> expect(ENTIER, e.right); // MOINS
        };
    }

    @Override
    public Type visitBinary(Expr.Binary e) {
        switch (e.op) {
            case PLUS -> {
                Type l = type(e.left), r = type(e.right);
                if (l == TEXTE || r == TEXTE) { // concaténation : tout type affichable
                    if (l == VIDE) throw mismatch(TEXTE, l, e.left);
                    if (r == VIDE) throw mismatch(TEXTE, r, e.right);
                    return TEXTE;
                }
                check(ENTIER, l, e.left);
                check(ENTIER, r, e.right);
                return ENTIER;
            }
            case MOINS, ETOILE, SLASH, MODULO -> {
                expect(ENTIER, e.left);
                expect(ENTIER, e.right);
                return ENTIER;
            }
            case INF, INF_EGAL, SUP, SUP_EGAL -> {
                expect(ENTIER, e.left);
                expect(ENTIER, e.right);
                return BOOLEEN;
            }
            case EGAL_EGAL, DIFF -> {
                Type l = type(e.left), r = type(e.right);
                if (l == VIDE) throw mismatch(r, l, e.left);
                check(l, r, e.right);
                return BOOLEEN;
            }
            default -> { // ET, OU
                expect(BOOLEEN, e.left);
                expect(BOOLEEN, e.right);
                return BOOLEEN;
            }
        }
    }

    @Override
    public Type visitCall(Expr.Call e) {
        Stmt.Function f = functions.get(e.name);
        if (f == null) throw new LangError("fonction '" + e.name + "' non définie", e.line, e.col);
        if (f.params.size() != e.args.size()) {
            throw new LangError("la fonction '" + f.name + "' attend " + f.params.size() + " argument(s), "
                    + e.args.size() + " donné(s)", e.line, e.col);
        }
        for (int i = 0; i < e.args.size(); i++) expect(f.params.get(i).type(), e.args.get(i));
        return f.returnType;
    }

    // ---------- outils ----------

    private Type type(Expr e) { return e.accept(this); }

    private Type expect(Type expected, Expr e) {
        check(expected, type(e), e);
        return expected;
    }

    private static void check(Type expected, Type found, Expr at) {
        if (expected != found) throw mismatch(expected, found, at);
    }

    private static LangError mismatch(Type expected, Type found, Expr at) {
        return new LangError("type " + expected + " attendu, " + found + " trouvé", at.line, at.col);
    }

    /** Vrai si l'instruction se termine forcément par un 'retour'. */
    static boolean alwaysReturns(Stmt s) {
        if (s instanceof Stmt.Return) return true;
        if (s instanceof Stmt.Block b) return b.stmts.stream().anyMatch(TypeChecker::alwaysReturns);
        if (s instanceof Stmt.If i) return i.otherwise != null && alwaysReturns(i.then) && alwaysReturns(i.otherwise);
        return false;
    }
}
