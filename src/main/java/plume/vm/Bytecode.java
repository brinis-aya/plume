package plume.vm;

import java.util.List;

/** Programme compilé : le code principal, les fonctions (indexées par CALL) et le nombre de globales. */
public record Bytecode(FunctionProto main, List<FunctionProto> functions, int globals) {

    public String disassemble() {
        StringBuilder sb = new StringBuilder();
        for (FunctionProto f : functions) section(sb, f);
        section(sb, main);
        return sb.toString();
    }

    private static void section(StringBuilder sb, FunctionProto f) {
        sb.append("== ").append(f.name).append(" (").append(f.arity).append(" param., ")
                .append(f.locals()).append(" emplacement(s) locaux) ==\n").append(f.chunk.disassemble()).append('\n');
    }
}
