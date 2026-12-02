# mini-langage

[![CI](https://github.com/brinis-aya/mini-langage/actions/workflows/ci.yml/badge.svg)](https://github.com/brinis-aya/mini-langage/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-blue)
![Tests](https://img.shields.io/badge/tests-128%20JUnit%205-brightgreen)
![Couverture](https://img.shields.io/badge/couverture%20lignes-98%25-brightgreen)

Un petit langage impératif **en français**, typé statiquement, et son interpréteur écrit en Java,
sans aucune bibliothèque externe (JUnit uniquement pour les tests).

```
fonction fact(n: entier): entier {
    si (n <= 1) { retour 1; }
    retour n * fact(n - 1);
}

var i: entier = 1;
tantque (i <= 5) {
    afficher("fact(" + i + ") = " + fact(i));
    i = i + 1;
}
```

```
$ java -jar target/mini-langage.jar examples/fact.ml
fact(1) = 1
fact(2) = 2
fact(3) = 6
fact(4) = 24
fact(5) = 120
```

## Le langage

| Élément | Syntaxe |
|---|---|
| Types | `entier` (64 bits), `booleen` (`vrai` / `faux`), `texte` |
| Variables | `var x: entier = 3;` puis `x = x + 1;` |
| Arithmétique | `+ - * / %`, `-x` (division entière, dépassement détecté) |
| Comparaisons | `< <= > >= == !=` |
| Logique | `&& \|\| !` (évaluation paresseuse) |
| Texte | `"a" + 1 + vrai` concatène (si un des deux opérandes est un `texte`) ; échappements `\n \t \" \\` |
| Conditions | `si (c) { } sinon si (c2) { } sinon { }` |
| Boucles | `tantque (c) { }` |
| Fonctions | `fonction nom(a: entier, b: texte): booleen { ... }` ; sans `: type`, la fonction ne retourne rien |
| Sortie | `afficher(expr);` |
| Commentaires | `// jusqu'à la fin de la ligne` |

Fonctions récursives (y compris croisées), portées locales par bloc avec masquage, paramètres passés par valeur,
variables globales visibles et modifiables depuis les fonctions.

### Messages d'erreur

Toutes les erreurs (lexicales, syntaxiques, de type, d'exécution) sont localisées :

```
$ java -jar target/mini-langage.jar examples/erreur.ml
Erreur ligne 5, col 16 : type texte attendu, entier trouvé
```

Exemples : `';' attendu, 'afficher' trouvé` · `variable 'y' non déclarée` · `la fonction 'f' attend 1 argument(s), 2 donné(s)` ·
`la fonction 'f' doit retourner une valeur de type entier dans tous les cas` · `division par zéro` ·
`dépassement de capacité entière` · `récursion trop profonde dans 'f'`.

## Grammaire (EBNF)

Notation : `{ x }` = zéro ou plusieurs, `[ x ]` = optionnel, `|` = alternative. Les terminaux sont entre guillemets.
Une règle = une méthode du `Parser` (descente récursive). La grammaire est **LL(1)** : un seul token de prévision suffit
à choisir chaque alternative.

```ebnf
programme   = { fonction | instruction } FIN ;
fonction    = "fonction" IDENT "(" [ param { "," param } ] ")" [ ":" type ] bloc ;
param       = IDENT ":" type ;
type        = "entier" | "booleen" | "texte" ;
bloc        = "{" { instruction } "}" ;
instruction = declaration | si | tantque | retour | afficher | bloc | instrExpr ;
declaration = "var" IDENT ":" type "=" expr ";" ;
si          = "si" "(" expr ")" bloc [ "sinon" ( si | bloc ) ] ;
tantque     = "tantque" "(" expr ")" bloc ;
retour      = "retour" [ expr ] ";" ;
afficher    = "afficher" "(" expr ")" ";" ;
instrExpr   = expr [ "=" expr ] ";" ;          (* contrainte : à gauche de "=", une variable seule *)

expr        = ou ;
ou          = et { "||" et } ;
et          = egalite { "&&" egalite } ;
egalite     = comparaison { ( "==" | "!=" ) comparaison } ;
comparaison = somme { ( "<" | "<=" | ">" | ">=" ) somme } ;
somme       = produit { ( "+" | "-" ) produit } ;
produit     = unaire { ( "*" | "/" | "%" ) unaire } ;
unaire      = ( "!" | "-" ) unaire | primaire ;
primaire    = ENTIER_LIT | TEXTE_LIT | "vrai" | "faux"
            | IDENT [ "(" [ expr { "," expr } ] ")" ]
            | "(" expr ")" ;
```

Lexèmes : `IDENT = lettre { lettre | chiffre | "_" }` (hors mots-clés) · `ENTIER_LIT = chiffre { chiffre }` ·
`TEXTE_LIT = '"' { caractère | échappement } '"'`.

Choix de conception :
- **Priorités** : une règle par niveau, du plus faible (`||`) au plus fort (unaire). La répétition `{ op suivant }`
  rend les opérateurs binaires associatifs à gauche (`10 - 4 - 3` = `3`).
- **Affectation en LL(1)** : `x = ...` et `x + 1;` commencent tous deux par `IDENT`. Plutôt que de regarder deux
  tokens d'avance, on analyse une expression, puis si un `=` suit on vérifie que c'était une variable seule
  (sinon : `cible d'affectation invalide`).
- **`sinon si`** sans accolades supplémentaires grâce à l'alternative `( si | bloc )`.

## Architecture

```
source ──► Lexer ──► Parser ──► TypeChecker ──► ConstantFolder ──► Interpreter ──► sortie
          tokens      AST       AST vérifié       AST optimisé
```

| Étape | Classes | Ce que ça montre |
|---|---|---|
| Analyse lexicale | [`Lexer`](src/main/java/minilang/lexer/Lexer.java), [`Token`](src/main/java/minilang/lexer/Token.java) (record), [`TokenType`](src/main/java/minilang/lexer/TokenType.java) (enum) | Automate fini écrit à la main, position ligne/colonne de chaque token |
| Analyse syntaxique | [`Parser`](src/main/java/minilang/parser/Parser.java) | Descente récursive LL(1), une méthode par règle de grammaire |
| AST | [`Expr`](src/main/java/minilang/ast/Expr.java), [`Stmt`](src/main/java/minilang/ast/Stmt.java) (classes abstraites) + 5 et 9 sous-classes | Héritage, nœuds immuables, `accept(Visitor)` |
| Analyse sémantique | [`TypeChecker`](src/main/java/minilang/semantique/TypeChecker.java), [`SymbolTable<T>`](src/main/java/minilang/semantique/SymbolTable.java) (pile de portées, générique) | Typage statique, portées, vérification que chaque chemin retourne une valeur |
| Optimisation (bonus) | [`ConstantFolder`](src/main/java/minilang/optim/ConstantFolder.java) | Pliage de constantes (`2*3` → `6`) et élimination de code mort (`si (faux)`, `tantque (faux)`) |
| Exécution | [`Interpreter`](src/main/java/minilang/interp/Interpreter.java) | Pattern Visitor, `retour` par exception, portée par appel |
| Façade / CLI | [`MiniLang`](src/main/java/minilang/MiniLang.java), [`Main`](src/main/java/minilang/Main.java) | Enchaînement des étapes, codes de sortie |

**Pattern Visitor.** `Expr.Visitor<R>` et `Stmt.Visitor<R>` sont implémentés par quatre classes indépendantes :
`TypeChecker` (calcule un `Type`), `Interpreter` (calcule une valeur), `ConstantFolder` (renvoie un nouvel AST) et
`AstPrinter` (renvoie un texte). Ajouter un traitement = ajouter un visiteur, sans toucher aux nœuds.

**`SymbolTable<T>` générique.** La même pile de portées sert au vérificateur (`T = Type`) et à l'interpréteur
(`T = valeur`). Chaque appel de fonction crée une nouvelle pile qui partage la portée globale.

**Pliage sûr.** `ConstantFolder` évalue les sous-expressions constantes avec l'interpréteur lui-même, donc le
résultat est identique par construction. Une opération qui échouerait (`1 / 0`) n'est pas pliée :
l'erreur reste une erreur d'exécution, à la bonne ligne et colonne.

## Tests

**128 tests JUnit 5**, couverture JaCoCo **98 % des lignes, 95 % des branches** (le build échoue sous 80 %).

| Classe de test | Tests | Contenu |
|---|---|---|
| `LexerTest` | 25 | tokens, mots-clés, opérateurs, échappements, commentaires, positions, erreurs |
| `ParserTest` | 24 | priorités et associativité (affichées en notation préfixée), instructions, erreurs de syntaxe |
| `TypeCheckerTest` | 31 | erreurs de type avec message exact, portées, retours, arité, récursivité croisée |
| `InterpreterTest` | 32 | programmes complets avec leur sortie attendue (factorielle, Fibonacci, PGCD, premiers…), erreurs d'exécution |
| `ConstantFolderTest` | 8 | pliage, code mort, sortie inchangée après optimisation |
| `SymbolTableTest` | 4 | déclaration, masquage, affectation, globales partagées |
| `MainTest` | 4 | ligne de commande, codes de sortie, messages sur stderr |

GitHub Actions lance `mvn verify` (tests + seuil de couverture) puis l'exemple à chaque push ; le rapport JaCoCo
est publié comme artefact du workflow.

## Lancer

Prérequis : JDK 21+ et Maven.

```bash
mvn verify                                    # compile, teste, vérifie la couverture
java -jar target/mini-langage.jar examples/fact.ml
java -jar target/mini-langage.jar examples/premiers.ml
```

Rapport de couverture : `target/site/jacoco/index.html`.

## Limites connues

- Pas de tableaux ni de lecture au clavier : le langage reste volontairement petit.
- Interpréteur par parcours d'arbre : simple et lisible, pas le plus rapide (une machine virtuelle à pile serait l'étape suivante).
- La récursion est bornée par la pile Java ; au-delà, erreur `récursion trop profonde`.

## Licence

MIT, BRINIS Aya.
