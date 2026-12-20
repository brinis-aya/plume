package plume.semantique;

import plume.interp.Builtins;
import plume.Avertissement;
import plume.CompileErrors;
import plume.LangError;
import plume.ast.Expr;
import plume.ast.Stmt;
import plume.ast.Type;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static plume.ast.Type.*;

/**
 * Analyse sémantique : typage statique et résolution des portées, avant toute exécution.
 * Un programme qui passe cette étape ne peut plus avoir d'erreur de type à l'exécution.
 * Les erreurs sont collectées instruction par instruction, pour toutes les signaler en une fois,
 * et l'analyse produit aussi des avertissements (variable jamais lue, code inaccessible).
 */
public final class TypeChecker implements Expr.Visitor<Type>, Stmt.Visitor<Void> {

    /** Fonction prédéfinie : taille(t) renvoie le nombre d'éléments d'un tableau ou de caractères d'un texte. */
    public static final String TAILLE = "taille";

    /** Ce que la table des symboles retient d'une variable. */
    private static final class Var {
        final Type type;
        final String name;
        final int line, col;
        boolean read;

        Var(String name, Type type, int line, int col) {
            this.name = name;
            this.type = type;
            this.line = line;
            this.col = col;
        }
    }

    private final Map<String, Stmt.Function> functions = new HashMap<>();
    private final List<LangError> errors = new ArrayList<>();
    private final List<Avertissement> warnings = new ArrayList<>();
    private SymbolTable<Var> symbols = new SymbolTable<>();
    private Stmt.Function current; // fonction en cours de vérification, null au niveau global
    private int loopDepth;

    /** Vérifie le programme ; lève les erreurs trouvées, renvoie les avertissements. */
    public List<Avertissement> check(List<Stmt> program) {
        // 1re passe : les signatures, pour permettre la récursivité (même croisée)
        for (Stmt s : program) {
            if (!(s instanceof Stmt.Function f)) continue;
            if (f.name.equals(TAILLE) || Builtins.index(f.name) >= 0) {
                errors.add(new LangError("'" + f.name + "' est une fonction prédéfinie", f.line, f.col));
            } else if (functions.putIfAbsent(f.name, f) != null) {
                errors.add(new LangError("fonction '" + f.name + "' déjà définie", f.line, f.col));
            }
        }
        checkAll(program);
        warnUnused(symbols.globals());
        CompileErrors.throwIfAny(errors);
        warnings.sort((a, b) -> a.line() != b.line() ? a.line() - b.line() : a.col() - b.col());
        return warnings;
    }

    /** Vérifie une suite d'instructions en continuant après une erreur, et repère le code inaccessible. */
    private void checkAll(List<Stmt> stmts) {
        boolean warned = false;
        for (int i = 0; i < stmts.size(); i++) {
            Stmt s = stmts.get(i);
            if (!warned && i > 0 && exits(stmts.get(i - 1), true)) {
                warnings.add(new Avertissement("code inaccessible", s.line, s.col));
                warned = true;
            }
            try {
                s.accept(this);
            } catch (LangError e) {
                errors.add(e);
            }
        }
    }

    private void warnUnused(Map<String, Var> scope) {
        for (Var v : scope.values()) {
            if (!v.read && !v.name.startsWith("$") && !v.name.startsWith("_")) {
                warnings.add(new Avertissement("variable '" + v.name + "' déclarée mais jamais lue", v.line, v.col));
            }
        }
    }

    // ---------- instructions ----------

    @Override
    public Void visitFunction(Stmt.Function f) {
        SymbolTable<Var> saved = symbols;
        int savedLoops = loopDepth;
        // la fonction voit les globales déclarées avant elle, puis ses paramètres
        symbols = new SymbolTable<>(new HashMap<>(saved.globals()));
        symbols.enter();
        current = f;
        loopDepth = 0;
        try {
            for (Stmt.Function.Param p : f.params) {
                if (!symbols.declare(p.name(), new Var(p.name(), p.type(), p.line(), p.col()))) {
                    throw new LangError("paramètre '" + p.name() + "' déjà déclaré", p.line(), p.col());
                }
            }
            f.body.accept(this);
            if (f.returnType != VIDE && !exits(f.body, false)) {
                throw new LangError("la fonction '" + f.name + "' doit retourner une valeur de type " + f.returnType
                        + " dans tous les cas", f.line, f.col);
            }
        } finally {
            current = null;
            loopDepth = savedLoops;
            symbols = saved;
        }
        return null;
    }

    @Override
    public Void visitVarDecl(Stmt.VarDecl s) {
        LangError err = null;
        try {
            expect(s.type, s.init);
        } catch (LangError e) {
            err = e; // on déclare quand même la variable, pour éviter des erreurs en cascade
        }
        if (!symbols.declare(s.name, new Var(s.name, s.type, s.line, s.col)) && err == null) {
            err = new LangError("variable '" + s.name + "' déjà déclarée dans cette portée", s.line, s.col);
        }
        if (err != null) throw err;
        return null;
    }

    @Override
    public Void visitAssign(Stmt.Assign s) {
        Type target;
        if (s.target instanceof Expr.Variable v) {
            Var var = symbols.lookup(v.name); // écrire n'est pas lire : pas de marquage
            if (var == null) throw new LangError("variable '" + v.name + "' non déclarée", v.line, v.col);
            target = var.type;
        } else {
            target = type(s.target);
        }
        expect(target, s.value);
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
        loopDepth++;
        try {
            s.body.accept(this);
        } finally {
            loopDepth--;
        }
        return null;
    }

    @Override
    public Void visitBreak(Stmt.Break s) {
        if (loopDepth == 0) throw new LangError("'sortir' en dehors d'une boucle", s.line, s.col);
        return null;
    }

    @Override
    public Void visitBlock(Stmt.Block s) {
        symbols.enter();
        checkAll(s.stmts);
        warnUnused(symbols.exit());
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
        Var v = symbols.lookup(e.name);
        if (v == null) throw new LangError("variable '" + e.name + "' non déclarée", e.line, e.col);
        v.read = true;
        return v.type;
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
        if (e.name.equals(TAILLE)) {
            arity(TAILLE, 1, e);
            Type t = type(e.args.get(0));
            if (!(t instanceof Tableau) && t != TEXTE) throw new LangError("type tableau ou texte attendu, " + t + " trouvé", e.args.get(0).line, e.args.get(0).col);
            return ENTIER;
        }
        int b = Builtins.index(e.name);
        if (b >= 0) {
            Builtins.Builtin builtin = Builtins.ALL.get(b);
            arity(builtin.name(), builtin.params().size(), e);
            for (int i = 0; i < e.args.size(); i++) expect(builtin.params().get(i), e.args.get(i));
            return builtin.returnType();
        }
        Stmt.Function f = functions.get(e.name);
        if (f == null) throw new LangError("fonction '" + e.name + "' non définie", e.line, e.col);
        arity(f.name, f.params.size(), e);
        for (int i = 0; i < e.args.size(); i++) expect(f.params.get(i).type(), e.args.get(i));
        return f.returnType;
    }

    @Override
    public Type visitIndex(Expr.Index e) {
        Type t = type(e.target);
        if (!(t instanceof Tableau tab)) throw new LangError("type tableau attendu, " + t + " trouvé", e.target.line, e.target.col);
        expect(ENTIER, e.index);
        return tab.element();
    }

    @Override
    public Type visitArrayLit(Expr.ArrayLit e) {
        Type first = type(e.elements.get(0));
        if (first == VIDE) throw new LangError("un tableau ne peut pas contenir de valeur vide", e.line, e.col);
        for (int i = 1; i < e.elements.size(); i++) expect(first, e.elements.get(i));
        return new Tableau(first);
    }

    @Override
    public Type visitNewArray(Expr.NewArray e) {
        expect(ENTIER, e.size);
        return new Tableau(e.elementType);
    }

    // ---------- outils ----------

    private Type type(Expr e) { return e.accept(this); }

    private Type expect(Type expected, Expr e) {
        check(expected, type(e), e);
        return expected;
    }

    private static void check(Type expected, Type found, Expr at) {
        if (!expected.equals(found)) throw mismatch(expected, found, at);
    }

    private static LangError mismatch(Type expected, Type found, Expr at) {
        return new LangError("type " + expected + " attendu, " + found + " trouvé", at.line, at.col);
    }

    private static void arity(String name, int expected, Expr.Call e) {
        if (expected != e.args.size()) {
            throw new LangError("la fonction '" + name + "' attend " + expected + " argument(s), "
                    + e.args.size() + " donné(s)", e.line, e.col);
        }
    }

    /**
     * Vrai si l'instruction ne laisse jamais l'exécution continuer après elle :
     * 'retour', ou 'sortir' si countBreak, ou un bloc / un si-sinon dont toutes les branches sortent.
     */
    static boolean exits(Stmt s, boolean countBreak) {
        if (s instanceof Stmt.Return) return true;
        if (s instanceof Stmt.Break) return countBreak;
        if (s instanceof Stmt.Block b) return b.stmts.stream().anyMatch(x -> exits(x, countBreak));
        if (s instanceof Stmt.If i) return i.otherwise != null && exits(i.then, countBreak) && exits(i.otherwise, countBreak);
        return false;
    }
}
