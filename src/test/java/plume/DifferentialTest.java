package plume;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Test différentiel aléatoire (« fuzzing ») : on génère des programmes bien typés au hasard
 * (graine fixe, donc reproductibles) et on vérifie que les quatre configurations
 * {arbre, VM} × {avec, sans optimisation} donnent la même sortie et les mêmes erreurs
 * (division par zéro, dépassement de capacité, à la même position).
 */
class DifferentialTest {

    static IntStream seeds() { return IntStream.range(0, 150); }

    @ParameterizedTest(name = "programme aléatoire n°{0}")
    @MethodSource("seeds")
    void quatreConfigurationsIdentiques(int seed) {
        String src = new Generator(new Random(seed)).program();
        Programs.Result reference = Programs.exec(src, Plume.Moteur.ARBRE, false);
        assertEquals(reference, Programs.exec(src, Plume.Moteur.ARBRE, true), src);
        assertEquals(reference, Programs.exec(src, Plume.Moteur.VM, false), src);
        assertEquals(reference, Programs.exec(src, Plume.Moteur.VM, true), src);
    }

    /** Générateur d'expressions et d'instructions bien typées. */
    private static final class Generator {
        private final Random rnd;

        Generator(Random rnd) { this.rnd = rnd; }

        String program() {
            StringBuilder sb = new StringBuilder("""
                    var a: entier = %d; var b: entier = %d; var p: booleen = %s;
                    var t: entier[] = [%d, %d, %d];
                    fonction f(x: entier, y: entier): entier { si (x > y) { retour x - y; } retour %s; }
                    """.formatted(small(), small(), rnd.nextBoolean() ? "vrai" : "faux",
                    small(), small(), small(), intExpr(2)));
            for (int i = 0; i < 6; i++) sb.append(statement());
            return sb.toString();
        }

        private String statement() {
            return switch (rnd.nextInt(6)) {
                case 0 -> "a = " + intExpr(3) + ";\n";
                case 1 -> "p = " + boolExpr(3) + ";\n";
                case 2 -> "si (" + boolExpr(2) + ") { afficher(" + intExpr(3) + "); } sinon { b = " + intExpr(2) + "; }\n";
                case 3 -> "pour i de 0 jusqua 2 { t[i] = t[i] + " + intExpr(2) + "; }\n";
                case 4 -> "afficher(\"r=\" + " + intExpr(3) + " + \" \" + " + boolExpr(2) + ");\n";
                default -> "afficher(t);\n";
            };
        }

        private String intExpr(int depth) {
            if (depth == 0 || rnd.nextInt(4) == 0) {
                return switch (rnd.nextInt(5)) {
                    case 0 -> "a";
                    case 1 -> "b";
                    case 2 -> "t[" + rnd.nextInt(3) + "]";
                    case 3 -> String.valueOf(rnd.nextInt(5) == 0 ? 4_000_000_000_000_000_000L : small());
                    default -> String.valueOf(small());
                };
            }
            return switch (rnd.nextInt(8)) {
                case 0 -> "(" + intExpr(depth - 1) + " + " + intExpr(depth - 1) + ")";
                case 1 -> "(" + intExpr(depth - 1) + " - " + intExpr(depth - 1) + ")";
                case 2 -> "(" + intExpr(depth - 1) + " * " + intExpr(depth - 1) + ")";
                case 3 -> "(" + intExpr(depth - 1) + " / " + intExpr(depth - 1) + ")";
                case 4 -> "(" + intExpr(depth - 1) + " % " + intExpr(depth - 1) + ")";
                case 5 -> "-" + intExpr(depth - 1);
                case 6 -> "f(" + intExpr(depth - 1) + ", " + intExpr(depth - 1) + ")";
                default -> "taille(t)";
            };
        }

        private String boolExpr(int depth) {
            if (depth == 0 || rnd.nextInt(4) == 0) return rnd.nextBoolean() ? "p" : (rnd.nextBoolean() ? "vrai" : "faux");
            String[] cmp = {"<", "<=", ">", ">=", "==", "!="};
            return switch (rnd.nextInt(4)) {
                case 0 -> "(" + intExpr(depth - 1) + " " + cmp[rnd.nextInt(cmp.length)] + " " + intExpr(depth - 1) + ")";
                case 1 -> "(" + boolExpr(depth - 1) + " && " + boolExpr(depth - 1) + ")";
                case 2 -> "(" + boolExpr(depth - 1) + " || " + boolExpr(depth - 1) + ")";
                default -> "!" + boolExpr(depth - 1);
            };
        }

        private int small() { return rnd.nextInt(21) - 5; }
    }
}
