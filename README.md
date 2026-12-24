# Plume

[![CI](https://github.com/brinis-aya/plume/actions/workflows/ci.yml/badge.svg)](https://github.com/brinis-aya/plume/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-blue)
![Tests](https://img.shields.io/badge/tests-370%20JUnit%205-brightgreen)
![Couverture](https://img.shields.io/badge/couverture%20lignes-97%25-brightgreen)

> Projet personnel qui prolonge le module Compilation (Licence 3 Informatique, Université de Mostaganem,
> 2024–2025, note obtenue au module : 18,5/20). Réalisé et publié sur GitHub en décembre 2026.

**Plume** est un langage impératif en français, typé statiquement, avec tableaux, fonctions récursives et
portées locales. Ce dépôt contient sa chaîne complète, écrite en Java sans aucune bibliothèque
(JUnit seulement pour les tests) :

- analyse lexicale ;
- analyse syntaxique LL(1) avec reprise sur erreur ;
- analyse sémantique, avec avertissements ;
- optimisation ;
- **deux moteurs d'exécution** : un interpréteur d'arbre, et un compilateur vers du bytecode exécuté par une machine virtuelle à pile.

```
fonction trier(t: entier[], bas: entier, haut: entier) {
    si (bas < haut) {
        var p: entier = partition(t, bas, haut);
        trier(t, bas, p - 1);
        trier(t, p + 1, haut);
    }
}

var t: entier[] = [27, 64, 53, 6, 35, 32];
trier(t, 0, taille(t) - 1);
afficher("trié : " + t);          // trié : [6, 27, 32, 35, 53, 64]
```

## Sommaire

1. [Le langage](#le-langage)
2. [Utilisation](#utilisation)
3. [Grammaire EBNF et preuve LL(1)](#grammaire-ebnf)
4. [Architecture](#architecture)
5. [La machine virtuelle](#la-machine-virtuelle)
6. [Diagnostics : erreurs et avertissements](#diagnostics)
7. [Tests](#tests)
8. [Performances](#performances)

## Le langage

| Élément | Syntaxe |
|---|---|
| Types de base | `entier` (64 bits), `booleen` (`vrai` / `faux`), `texte` |
| Tableaux | `entier[]`, `texte[][]`… ; littéral `[1, 2, 3]`, création `nouveau entier[n]` (valeurs par défaut `0`, `faux`, `""`), accès `t[i]`, affectation `t[i] = v`, `taille(t)` |
| Variables | `var x: entier = 3;` puis `x = x + 1;` |
| Arithmétique | `+ - * / %`, `-x` : division entière, dépassement de capacité détecté |
| Comparaisons | `< <= > >= == !=` (sur les tableaux, `==` compare les références) |
| Logique | `&& \|\| !`, évaluation paresseuse |
| Texte | `"n = " + 4 + vrai + [1, 2]` concatène si l'un des opérandes est un `texte` ; échappements `\n \t \" \\` |
| Fonctions sur les textes | `taille(s)`, `majuscules(s)`, `minuscules(s)`, `contient(s, motif)`, `sous_texte(s, debut, fin)` (fin exclue), `position(s, motif)` (première occurrence, à partir de 0, ou `-1`), `remplacer(s, a, b)` (toutes les occurrences) |
| Conditions | `si (c) { } sinon si (c2) { } sinon { }` |
| Boucles | `tantque (c) { }`, `pour i de 1 jusqua n { }` (bornes incluses, borne évaluée une fois), `sortir;` |
| Fonctions | `fonction f(a: entier, t: texte[]): booleen { ... }` ; sans `: type`, elle ne retourne rien |
| Sortie | `afficher(expr);` |
| Commentaires | `// jusqu'à la fin de la ligne` |

Le langage gère aussi :
- la récursivité, y compris croisée (deux fonctions qui s'appellent l'une l'autre) ;
- les portées par bloc, avec masquage d'une variable par une autre de même nom ;
- les entiers et booléens passés par valeur, les tableaux passés par référence ;
- les variables globales, visibles depuis les fonctions déclarées après elles.

Exemples complets dans [`examples/`](examples) :
- [`fact.plm`](examples/fact.plm) : factorielle ;
- [`tri.plm`](examples/tri.plm) : tri rapide et recherche dichotomique ;
- [`matrice.plm`](examples/matrice.plm) : triangle de Pascal et produit de matrices ;
- [`mots.plm`](examples/mots.plm) : textes, `sortir` et FizzBuzz ;
- [`palindromes.plm`](examples/palindromes.plm) : palindromes sans tenir compte de la casse ni de la ponctuation ;
- [`cesar.plm`](examples/cesar.plm) : chiffre de César et attaque par force brute ;
- [`statistiques.plm`](examples/statistiques.plm) : découpage d'une phrase en mots, mot le plus long, recherche d'un motif ;
- [`premiers.plm`](examples/premiers.plm) : nombres premiers et PGCD ;
- [`erreurs.plm`](examples/erreurs.plm) : un fichier qui contient plusieurs erreurs ;
- [`bench.plm`](examples/bench.plm) : banc d'essai des deux moteurs.

## Utilisation

Prérequis : JDK 21+ et Maven.

```bash
mvn verify                                   # compile, lance les 370 tests, vérifie la couverture (≥ 80 %)
java -jar target/plume.jar examples/tri.plm  # exécute (machine virtuelle par défaut)
```

| Option | Effet |
|---|---|
| `--arbre` | exécute avec l'interpréteur d'arbre au lieu de la VM |
| `--ast` | affiche l'arbre syntaxique (après optimisation) |
| `--bytecode` | affiche le bytecode désassemblé |
| `--sans-optim` | désactive le pliage de constantes et l'élimination de code mort |
| `--temps` | affiche le temps d'exécution |

Codes de sortie : `0` succès, `1` erreur dans le programme, `2` mauvaise utilisation ou fichier illisible.

## Grammaire EBNF

Notation : `{ x }` = zéro ou plusieurs, `[ x ]` = optionnel, `|` = alternative, terminaux entre guillemets.
Chaque règle correspond à une méthode de [`Parser`](src/main/java/plume/parser/Parser.java), en descente récursive.

```ebnf
programme   = { fonction | instruction } FIN ;
fonction    = "fonction" IDENT "(" [ param { "," param } ] ")" [ ":" type ] bloc ;
param       = IDENT ":" type ;
type        = typeBase { "[" "]" } ;
typeBase    = "entier" | "booleen" | "texte" ;
bloc        = "{" { instruction } "}" ;
instruction = declaration | si | tantque | pour | sortir | retour | afficher | bloc | instrExpr ;
declaration = "var" IDENT ":" type "=" expr ";" ;
si          = "si" "(" expr ")" bloc [ "sinon" ( si | bloc ) ] ;
tantque     = "tantque" "(" expr ")" bloc ;
pour        = "pour" IDENT "de" expr "jusqua" expr bloc ;
sortir      = "sortir" ";" ;
retour      = "retour" [ expr ] ";" ;
afficher    = "afficher" "(" expr ")" ";" ;
instrExpr   = expr [ "=" expr ] ";" ;      (* contrainte : à gauche de "=", une variable ou un accès t[i] *)

expr        = ou ;
ou          = et { "||" et } ;
et          = egalite { "&&" egalite } ;
egalite     = comparaison { ( "==" | "!=" ) comparaison } ;
comparaison = somme { ( "<" | "<=" | ">" | ">=" ) somme } ;
somme       = produit { ( "+" | "-" ) produit } ;
produit     = unaire { ( "*" | "/" | "%" ) unaire } ;
unaire      = ( "!" | "-" ) unaire | postfixe ;
postfixe    = primaire { "[" expr "]" } ;
primaire    = ENTIER_LIT | TEXTE_LIT | "vrai" | "faux"
            | IDENT [ "(" [ expr { "," expr } ] ")" ]
            | "(" expr ")"
            | "[" expr { "," expr } "]"
            | "nouveau" typeBase "[" expr "]" { "[" "]" } ;
```

Lexèmes : `IDENT = (lettre | "_") { lettre | chiffre | "_" }` (hors mots-clés) · `ENTIER_LIT = chiffre { chiffre }` ·
`TEXTE_LIT = '"' { caractère | "\" ("n" | "t" | '"' | "\") } '"'`.

### Pourquoi la grammaire est LL(1)

Une grammaire est LL(1) si, à chaque choix, les ensembles PREMIER (FIRST) des alternatives sont disjoints. Pour une partie optionnelle `[ x ]` ou répétée `{ x }`, il faut aussi que PREMIER(x) soit disjoint de ce qui peut suivre (SUIVANT, ou FOLLOW).

| Choix | Ensembles PREMIER des alternatives |
|---|---|
| `programme` | `fonction` → {`fonction`} · `instruction` → tout le reste |
| `instruction` | {`var`} · {`si`} · {`tantque`} · {`pour`} · {`sortir`} · {`retour`} · {`afficher`} · {`{`} · PREMIER(expr) |
| PREMIER(expr) | {ENTIER_LIT, TEXTE_LIT, `vrai`, `faux`, IDENT, `(`, `[`, `nouveau`, `!`, `-`} : disjoint de tous les mots-clés d'instruction |
| `primaire` | les sept alternatives commencent par sept terminaux différents |
| `si … [ "sinon" … ]` | pas d'ambiguïté du « sinon pendant » : les branches sont toujours des blocs entre accolades |
| `retour [ expr ] ";"` | `;` ∉ PREMIER(expr) |
| `type { "[" "]" }` | SUIVANT(type) = {`=`, `,`, `)`, `{`} ne contient pas `[` |

Choix de conception :
- **Priorités** : une règle par niveau, du plus faible (`||`) au plus fort (`postfixe`). La répétition
  `{ op suivant }` rend les opérateurs binaires associatifs à gauche (`10 - 4 - 3` = `3`).
- **Affectation** : `x = 1;` et `x + 1;` commencent tous deux par IDENT. Plutôt que de regarder deux tokens
  d'avance, on analyse une expression, puis si `=` suit on vérifie qu'il s'agit d'une variable ou d'un `t[i]`
  (sinon : `cible d'affectation invalide`).
- **`nouveau entier[3][]`** : après `nouveau`, un `[` appartient à la création du tableau. Ce conflit est tranché
  en faveur de la création, comme en Java, et comme pour le « sinon pendant » dans d'autres langages.
  Pour indexer le résultat, on écrit `(nouveau entier[3])[0]`.
- **`pour`** est du sucre syntaxique : le parser le traduit en
  `{ var i = début; var $fin = fin; tantque (i <= $fin) { corps  i = i + 1; } }`.
  La variable `$fin` ne peut pas entrer en conflit avec une variable de l'utilisateur, car `$` est interdit dans les identifiants.

### L'automate de l'analyseur lexical

```mermaid
stateDiagram-v2
    direction LR
    [*] --> Debut
    Debut --> Debut : espace, fin de ligne
    Debut --> Commentaire : //
    Commentaire --> Debut : fin de ligne
    Debut --> Entier : chiffre
    Entier --> Entier : chiffre
    Entier --> [*] : autre (ENTIER_LIT)
    Debut --> Ident : lettre ou _
    Ident --> Ident : lettre, chiffre, _
    Ident --> [*] : autre (mot-clé ou IDENT)
    Debut --> Chaine : "
    Chaine --> Chaine : caractère
    Chaine --> Echappement : \
    Echappement --> Chaine : n t " \
    Chaine --> [*] : " (TEXTE_LIT)
    Debut --> Comparaison : < > = !
    Comparaison --> [*] : = (<= >= == !=)
    Comparaison --> [*] : autre (< > = !)
    Debut --> Et : &
    Et --> [*] : & (&&)
    Debut --> Ou : |
    Ou --> [*] : | (||)
```

## Architecture

```mermaid
flowchart LR
    S[source .plm] --> L[Lexer] -->|tokens| P[Parser] -->|AST| T[TypeChecker] -->|AST typé| O[ConstantFolder]
    O -->|AST optimisé| I[Interpreter<br/>parcours d'arbre]
    O --> C[Compiler] -->|bytecode| V[VM à pile]
```

| Étape | Classes | Ce que ça montre |
|---|---|---|
| Analyse lexicale | [`Lexer`](src/main/java/plume/lexer/Lexer.java), [`Token`](src/main/java/plume/lexer/Token.java) (record), [`TokenType`](src/main/java/plume/lexer/TokenType.java) (enum) | Automate fini écrit à la main, positions ligne/colonne, reprise après un caractère invalide |
| Analyse syntaxique | [`Parser`](src/main/java/plume/parser/Parser.java) | Descente récursive LL(1), récupération sur erreur (mode panique), sucre syntaxique |
| AST | [`Expr`](src/main/java/plume/ast/Expr.java) (8 sous-classes), [`Stmt`](src/main/java/plume/ast/Stmt.java) (10 sous-classes) | Classes abstraites, nœuds immuables, `accept(Visitor)` |
| Types | [`Type`](src/main/java/plume/ast/Type.java) | Interface scellée (`sealed`) : un `enum` pour les types de base et un `record` récursif pour `T[]` |
| Analyse sémantique | [`TypeChecker`](src/main/java/plume/semantique/TypeChecker.java), [`SymbolTable<T>`](src/main/java/plume/semantique/SymbolTable.java) | Typage statique, pile de portées générique, analyse des chemins de retour, avertissements |
| Optimisation | [`ConstantFolder`](src/main/java/plume/optim/ConstantFolder.java) | Pliage de constantes (`2*3` → `6`), élimination de code mort (`si (faux)`, `tantque (faux)`) |
| Exécution 1 | [`Interpreter`](src/main/java/plume/interp/Interpreter.java) | Visitor qui calcule des valeurs ; `retour` et `sortir` par exceptions |
| Exécution 2 | [`Compiler`](src/main/java/plume/vm/Compiler.java), [`Chunk`](src/main/java/plume/vm/Chunk.java), [`OpCode`](src/main/java/plume/vm/OpCode.java), [`VM`](src/main/java/plume/vm/VM.java) | Génération de code, résolution des variables en numéros de case, backpatching des sauts |
| Sémantique partagée | [`Ops`](src/main/java/plume/interp/Ops.java) | Une seule définition des opérations et de leurs erreurs pour les deux moteurs et l'optimiseur |
| Façade / CLI | [`Plume`](src/main/java/plume/Plume.java), [`Main`](src/main/java/plume/Main.java) | Enchaînement des étapes, options, codes de sortie |

**Pattern Visitor.** `Expr.Visitor<R>` et `Stmt.Visitor<R>` sont implémentés par **cinq** classes :

| Classe | Ce qu'elle renvoie |
|---|---|
| `TypeChecker` | un `Type` |
| `Interpreter` | une valeur |
| `ConstantFolder` | un nouvel AST |
| `Compiler` | du bytecode |
| `AstPrinter` | du texte |

Pour ajouter un traitement, on ajoute un visiteur, sans toucher aux nœuds de l'arbre.

**`SymbolTable<T>` générique.** La même pile de portées sert au vérificateur, qui y range des informations de type et d'usage, et à l'interpréteur, qui y range des valeurs.

**Optimisation sûre.** `ConstantFolder` évalue les sous-expressions constantes avec l'interpréteur lui-même,
donc leur valeur est identique par construction. Une opération qui échouerait (`1 / 0`) n'est pas pliée : elle
reste une erreur d'exécution, signalée à la bonne position.

## La machine virtuelle

Le compilateur parcourt l'AST et produit, pour chaque fonction, un `Chunk` contenant trois choses :
- un tableau d'entiers : chaque instruction, suivie de ses opérandes ;
- une table de constantes ;
- pour chaque case du tableau, la ligne et la colonne du source correspondant, pour que la VM signale ses erreurs au même endroit que l'interpréteur.

Le jeu d'instructions compte 32 instructions :
- pile : `CONST`, `POP` ;
- variables : `LOAD_LOCAL`, `STORE_LOCAL`, `LOAD_GLOBAL`, `STORE_GLOBAL` ;
- calcul : `ADD`, `SUB`, `MUL`, `DIV`, `MOD`, `NEG`, `NOT` ;
- comparaisons : `EQ`, `NE`, `LT`, `LE`, `GT`, `GE` ;
- sauts : `JUMP`, `JUMP_IF_FALSE`, et `JUMP_IF_FALSE_KEEP` / `JUMP_IF_TRUE_KEEP` pour le court-circuit de `&&` et `||` ;
- appels : `CALL`, `RETURN`, `RETURN_VOID` ;
- tableaux : `ARRAY`, `NEW_ARRAY`, `INDEX_GET`, `INDEX_SET`, `LEN` ;
- sortie : `PRINT`.

```
$ java -jar target/plume.jar --bytecode examples/fact.plm
== fact (1 param., 1 emplacement(s) locaux) ==
0000  L2   LOAD_LOCAL         0
0002  L2   CONST              0    ; 1
0004  L2   LE
0005  L2   JUMP_IF_FALSE      10
0007  L2   CONST              0    ; 1
0009  L2   RETURN
0010  L3   LOAD_LOCAL         0
0012  L3   LOAD_LOCAL         0
0014  L3   CONST              0    ; 1
0016  L3   SUB
0017  L3   CALL               0
0019  L3   MUL
0020  L3   RETURN
0021  L1   RETURN_VOID
```

Choix d'implémentation :
- **Résolution à la compilation.** Chaque variable devient un numéro de case : locale (dans le cadre de la fonction) ou globale. À l'exécution, il n'y a plus de table de hachage ni de recherche par nom.
  Les cases des blocs voisins sont réutilisées : `{ var x … } { var z … }` partagent la même case.
- **Une seule pile de valeurs.** Un appel y réserve un cadre `[arguments | locales | calculs intermédiaires]` repéré par `base`.
  Les arguments empilés par l'appelant deviennent directement les premières locales de l'appelé : aucune copie.
- **Backpatching.** Les sauts vers l'avant (`si`, `sortir`, fin de boucle) sont émis avec une adresse provisoire, corrigée quand la cible est connue.
- **Limite de récursion identique** dans les deux moteurs : 10 000 appels imbriqués. L'interpréteur d'arbre tourne dans un fil d'exécution à grande pile pour l'atteindre.

## Diagnostics

Toutes les erreurs sont localisées, au format `Erreur ligne L, col C : message`, suivi de la ligne du source
et d'un `^` sous la colonne fautive (les avertissements aussi). Le parser et le vérificateur
**continuent après une erreur**, pour toutes les signaler en une seule fois :

```
$ java -jar target/plume.jar examples/erreurs.plm
Erreur ligne 6, col 16 : type texte attendu, entier trouvé
  6 | var t: texte = double(4);
    |                ^
Erreur ligne 8, col 10 : variable 'y' non déclarée
  8 | afficher(y);
    |          ^
Erreur ligne 9, col 5 : type booleen attendu, entier trouvé
  9 | si (x) { afficher("x"); }
    |     ^
Erreur ligne 10, col 1 : 'sortir' en dehors d'une boucle
 10 | sortir;
    | ^
```

L'extrait vient de [`LangError.render`](src/main/java/plume/LangError.java) : les tabulations du début de ligne sont
recopiées pour que le `^` reste aligné, et la gouttière a la largeur du plus grand numéro de ligne du fichier.

- **Reprise lexicale** : un caractère invalide est signalé puis ignoré. Une séquence d'échappement inconnue
  est signalée, puis la chaîne est lue jusqu'à son guillemet fermant.
- **Reprise syntaxique (mode panique)** : après une erreur, on saute les tokens jusqu'à une frontière d'instruction
  (`;`, `}` ou un mot-clé de début d'instruction). L'analyse avance toujours d'au moins un token, donc elle ne peut pas boucler à l'infini.
- **Reprise sémantique** : chaque instruction est vérifiée indépendamment. Une déclaration fautive déclare
  quand même sa variable, pour éviter des erreurs en cascade.
- **Avertissements** (n'empêchent pas l'exécution) : `variable 'x' déclarée mais jamais lue`, `code inaccessible`
  après un `retour` ou un `sortir`. Les noms qui commencent par `_` sont ignorés.

Les erreurs d'exécution :
- `division par zéro` ;
- `dépassement de capacité entière` ;
- `indice 3 hors limites (taille 3)` ;
- `taille de tableau négative` ;
- `sous_texte(1, 5) hors limites (taille 3)` ;
- `récursion trop profonde dans 'f'`.

Les erreurs de compilation :
- arité (`la fonction 'f' attend 1 argument(s), 2 donné(s)`) ;
- `la fonction 'f' doit retourner une valeur de type entier dans tous les cas` ;
- variable non déclarée, déjà déclarée, etc.

## Tests

**370 tests JUnit 5**. Couverture JaCoCo : **97 % des lignes et 96 % des branches**. Le build échoue si la couverture passe sous 80 %.

| Classe de test | Tests | Contenu |
|---|---|---|
| `LexerTest` | 27 | tokens, mots-clés, opérateurs, échappements, commentaires, positions, reprise sur erreur |
| `ParserTest` | 24 | priorités et associativité (affichées en notation préfixée), instructions, erreurs de syntaxe |
| `TypeCheckerTest` | 31 | erreurs de type avec message exact, portées, chemins de retour, arité, récursivité croisée |
| `InterpreterTest` | 32 | programmes complets et leur sortie (factorielle, Fibonacci, PGCD, premiers…), erreurs d'exécution |
| `ArrayTest` | 23 | littéraux, `nouveau`, 2D, passage par référence, bornes, erreurs de type sur les tableaux |
| `LoopTest` | 9 | `pour` (bornes, intervalle vide, borne évaluée une fois), `sortir` dans des boucles imbriquées |
| `TexteTest` | 16 | fonctions prédéfinies sur les textes (`taille`, `majuscules`, `sous_texte`, `position`, `remplacer`…) sur les deux moteurs |
| `DiagnosticsTest` | 17 | plusieurs erreurs en une passe, absence de cascade, avertissements, extraits avec caret (tabulations, gouttière) |
| `VmTest` | 10 | désassemblage, réutilisation des cases, court-circuit, récursion profonde, croissance de la pile |
| `ConstantFolderTest` | 8 | pliage, code mort, sortie inchangée après optimisation |
| `DifferentialTest` | 150 | programmes générés aléatoirement (voir ci-dessous) |
| `SymbolTableTest` | 4 | déclaration, masquage, affectation, globales partagées |
| `MainTest` | 19 | options de la ligne de commande, codes de sortie, tous les exemples sur les deux moteurs |

**Tests différentiels.** Le même programme doit donner exactement la même sortie et les mêmes erreurs, à la même position, dans les deux moteurs :
- chaque programme des tests est exécuté **à la fois** par l'interpréteur d'arbre et par la VM, et les deux résultats sont comparés ;
- `DifferentialTest` génère en plus 150 programmes bien typés au hasard, avec une graine fixe pour qu'ils soient reproductibles. Ils combinent arithmétique, comparaisons, `&&`/`||`, tableaux, appels de fonction, `si` et `pour`, et utilisent de grandes constantes pour provoquer des dépassements de capacité. Chacun doit donner le même résultat dans les **quatre** configurations {arbre, VM} × {avec, sans optimisation}.

GitHub Actions lance `mvn verify` (tests et seuil de couverture) puis les exemples à chaque push. Le rapport JaCoCo est publié comme artefact du workflow.

## Performances

`fib(30)` récursif ([`examples/bench.plm`](examples/bench.plm)), soit environ 2,7 millions d'appels. Temps mesurés avec `--temps`
(JDK 25, Windows, moyenne de 3 exécutions, JVM froide) :

| Moteur | Temps |
|---|---|
| Interpréteur d'arbre (`--arbre`) | ~785 ms |
| Machine virtuelle (défaut) | ~190 ms |

La VM est environ **4 fois plus rapide**. Elle n'a ni recherche de variable par nom, ni exception pour `retour`, ni
appel de méthode par nœud visité, et son code est un simple tableau d'entiers.

## Limites connues

- Pas de lecture au clavier ni de chaînes indexables : le langage reste volontairement compact.
- La VM est un interpréteur de bytecode (pas de compilation JIT) ; les valeurs restent des objets Java (`Long`, `Boolean`).
- `==` sur deux tableaux compare les références, pas le contenu.

## Licence

MIT, BRINIS Aya.
