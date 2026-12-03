package plume.vm;

import plume.interp.Interpreter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Bytecode d'une fonction : une suite d'entiers (instruction puis opérandes), la table des constantes,
 * et pour chaque case sa position dans le source, pour localiser les erreurs d'exécution.
 */
public final class Chunk {

    private int[] code = new int[32];
    private int[] lines = new int[32];
    private int[] cols = new int[32];
    private int size;
    private final List<Object> constants = new ArrayList<>();

    /** Ajoute une instruction et ses opérandes ; renvoie l'adresse de l'instruction. */
    public int emit(OpCode op, int line, int col, int... operands) {
        if (operands.length != op.operands) throw new IllegalArgumentException(op + " attend " + op.operands + " opérande(s)");
        int at = size;
        write(op.ordinal(), line, col);
        for (int o : operands) write(o, line, col);
        return at;
    }

    private void write(int value, int line, int col) {
        if (size == code.length) {
            code = Arrays.copyOf(code, size * 2);
            lines = Arrays.copyOf(lines, size * 2);
            cols = Arrays.copyOf(cols, size * 2);
        }
        code[size] = value;
        lines[size] = line;
        cols[size] = col;
        size++;
    }

    /** Remplace l'opérande d'un saut émis à l'adresse 'jump' par l'adresse courante. */
    public void patchJump(int jump) { code[jump + 1] = size; }

    public int addConstant(Object value) {
        int i = constants.indexOf(value); // Object[] n'est jamais égal qu'à lui-même : pas de partage accidentel
        if (i >= 0 && !(value instanceof Object[])) return i;
        constants.add(value);
        return constants.size() - 1;
    }

    public int size() { return size; }

    /** Le tableau d'instructions (lu directement par la VM, pour la vitesse). */
    int[] code() { return code; }

    public Object constant(int i) { return constants.get(i); }

    public int line(int at) { return lines[at]; }

    public int col(int at) { return cols[at]; }

    /** Listing lisible : adresse, ligne source, instruction, opérandes. */
    public String disassemble() {
        StringBuilder sb = new StringBuilder();
        for (int at = 0; at < size; ) {
            OpCode op = OpCode.of(code[at]);
            sb.append(String.format("%04d  L%-3d %-18s", at, lines[at], op));
            for (int k = 1; k <= op.operands; k++) sb.append(' ').append(code[at + k]);
            if (op == OpCode.CONST || op == OpCode.NEW_ARRAY) {
                Object c = constants.get(code[at + 1]);
                sb.append("    ; ").append(c instanceof String s ? "\"" + s + "\"" : Interpreter.str(c));
            }
            sb.append('\n');
            at += 1 + op.operands;
        }
        return sb.toString();
    }
}
