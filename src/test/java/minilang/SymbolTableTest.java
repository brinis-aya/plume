package minilang;

import minilang.semantique.SymbolTable;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SymbolTableTest {

    @Test
    void declarationEtRecherche() {
        SymbolTable<String> t = new SymbolTable<>();
        assertTrue(t.declare("x", "a"));
        assertFalse(t.declare("x", "b"));
        assertEquals("a", t.lookup("x"));
        assertNull(t.lookup("y"));
    }

    @Test
    void porteesImbriqueesEtMasquage() {
        SymbolTable<Integer> t = new SymbolTable<>();
        t.declare("x", 1);
        t.enter();
        assertEquals(2, t.depth());
        assertTrue(t.declare("x", 2));
        assertEquals(2, t.lookup("x"));
        t.exit();
        assertEquals(1, t.lookup("x"));
    }

    @Test
    void affectationDansLaPorteeLaPlusInterneQuiContientLeNom() {
        SymbolTable<Integer> t = new SymbolTable<>();
        t.declare("x", 1);
        t.enter();
        assertTrue(t.assign("x", 5));
        assertFalse(t.assign("inconnu", 0));
        t.exit();
        assertEquals(5, t.lookup("x"));
    }

    @Test
    void globalesPartagees() {
        Map<String, Integer> globals = new HashMap<>();
        SymbolTable<Integer> a = new SymbolTable<>(globals);
        SymbolTable<Integer> b = new SymbolTable<>(a.globals());
        a.declare("g", 1);
        b.assign("g", 2);
        assertEquals(2, a.lookup("g"));
        assertSame(globals, b.globals());
    }
}
