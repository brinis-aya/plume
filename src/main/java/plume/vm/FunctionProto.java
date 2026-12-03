package plume.vm;

/** Fonction compilée : son bytecode et la taille de son cadre de pile (paramètres + variables locales). */
public final class FunctionProto {
    public final String name;
    public final int arity;
    public final Chunk chunk = new Chunk();
    int nLocals;

    public FunctionProto(String name, int arity) {
        this.name = name;
        this.arity = arity;
        this.nLocals = arity;
    }

    public int locals() { return nLocals; }
}
