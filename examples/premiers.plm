// Nombres premiers jusqu'à 30 et PGCD, avec booléens et boucles imbriquées
fonction premier(n: entier): booleen {
    si (n < 2) { retour faux; }
    var d: entier = 2;
    tantque (d * d <= n) {
        si (n % d == 0) { retour faux; }
        d = d + 1;
    }
    retour vrai;
}

fonction pgcd(a: entier, b: entier): entier {
    tantque (b != 0) {
        var t: entier = b;
        b = a % b;
        a = t;
    }
    retour a;
}

var n: entier = 2;
var liste: texte = "";
tantque (n <= 30) {
    si (premier(n)) { liste = liste + n + " "; }
    n = n + 1;
}
afficher("premiers : " + liste);
afficher("pgcd(84, 36) = " + pgcd(84, 36));
