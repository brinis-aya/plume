package plume;

import org.junit.jupiter.api.Test;
import plume.vm.Bytecode;
import plume.vm.Chunk;
import plume.vm.Compiler;
import plume.vm.OpCode;

import static org.junit.jupiter.api.Assertions.*;
import static plume.Programs.run;

/** Compilation en bytecode et machine virtuelle. */
class VmTest {

    private static Bytecode compile(String src) {
        return new Compiler().compile(Plume.compile(src, false).program());
    }

    @Test
    void desassemblageDUneExpression() {
        String listing = compile("var x: entier = 2; afficher(x * 3 + 1);").main().chunk.disassemble();
        assertTrue(listing.contains("STORE_GLOBAL       0"), listing);
        assertTrue(listing.contains("CONST              1    ; 3"), listing);
        assertTrue(listing.lines().map(l -> l.substring(11).split(" ")[0]).toList()
                .containsAll(java.util.List.of("LOAD_GLOBAL", "MUL", "ADD", "PRINT", "RETURN_VOID")));
    }

    @Test
    void lesConstantesIdentiquesSontPartagees() {
        Chunk c = new Chunk();
        assertEquals(c.addConstant(5L), c.addConstant(5L));
        assertNotEquals(c.addConstant(5L), c.addConstant("5"));
    }

    @Test
    void mauvaisNombreDOperandesRefuse() {
        assertThrows(IllegalArgumentException.class, () -> new Chunk().emit(OpCode.CONST, 1, 1));
    }

    @Test
    void lesCasesLocalesDesBlocsFreresSontReutilisees() {
        Bytecode b = compile("""
                fonction f(a: entier) {
                    { var x: entier = 1; var y: entier = 2; afficher(x + y); }
                    { var z: entier = 3; afficher(z); }
                }
                """);
        assertEquals(3, b.functions().get(0).locals()); // a, puis x/z et y partagent leurs cases
    }

    @Test
    void lesVariablesDUnBlocDuProgrammeSontLocales() {
        Bytecode b = compile("var g: entier = 1; { var l: entier = 2; afficher(l + g); }");
        assertEquals(1, b.globals());
        assertEquals(1, b.main().locals());
    }

    @Test
    void sautsCourtCircuit() {
        String listing = compile("var a: booleen = vrai; afficher(a && faux || a);").disassemble();
        assertTrue(listing.contains("JUMP_IF_FALSE_KEEP"));
        assertTrue(listing.contains("JUMP_IF_TRUE_KEEP"));
    }

    @Test
    void recursionProfondeAccepteeParLesDeuxMoteurs() {
        assertEquals("40504500\n", run("""
                fonction somme(n: entier): entier { si (n == 0) { retour 0; } retour n + somme(n - 1); }
                afficher(somme(9000));
                """));
    }

    @Test
    void recursionInfinieMemeMessageDansLesDeuxMoteurs() {
        assertEquals("Erreur ligne 1, col 44 : récursion trop profonde dans 'f'",
                Programs.error("fonction f(n: entier): entier { retour 1 + f(n + 1); } afficher(f(0));"));
    }

    @Test
    void laPileGranditAvecDeGrosCadres() {
        StringBuilder src = new StringBuilder("fonction f(): entier {\n");
        for (int i = 0; i < 2000; i++) src.append("var v").append(i).append(": entier = ").append(i).append(";\n");
        src.append("retour v1999; }\n afficher([f(), f()]);");
        assertEquals("[1999, 1999]\n", run(src.toString()));
    }

    @Test
    void sortieInchangeeSansOptimisation() {
        String src = "var x: entier = 2 * 3; si (faux) { afficher(0); } afficher(x + 4 * 5);";
        for (Plume.Moteur m : Plume.Moteur.values()) {
            assertEquals(new Programs.Result("26\n", null), Programs.exec(src, m, false));
        }
    }
}
