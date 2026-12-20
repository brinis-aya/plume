package plume.vm;

import plume.LangError;
import plume.interp.Interpreter;
import plume.interp.Builtins;
import plume.interp.Ops;

import java.io.PrintStream;
import java.util.Arrays;
import java.util.Objects;

/**
 * Machine virtuelle à pile. Une seule pile de valeurs : chaque appel y réserve un cadre
 * [arguments | variables locales | calculs intermédiaires], repéré par 'base'.
 * Boucle « fetch / decode / execute » sur le bytecode produit par {@link Compiler}.
 */
public final class VM {

    private static final class Frame {
        final FunctionProto fn;
        final int base;
        int ip;

        Frame(FunctionProto fn, int base) {
            this.fn = fn;
            this.base = base;
        }
    }

    private final PrintStream out;
    private Object[] stack = new Object[1024];
    private int sp;
    private final Frame[] frames = new Frame[Interpreter.MAX_APPELS + 1];
    private int fp;

    public VM(PrintStream out) {
        this.out = out;
    }

    public void run(Bytecode program) {
        Object[] globals = new Object[program.globals()];
        FunctionProto[] functions = program.functions().toArray(new FunctionProto[0]);

        Frame frame = new Frame(program.main(), 0);
        frames[fp++] = frame;
        reserve(program.main().nLocals);
        sp = program.main().nLocals;
        Chunk chunk = frame.fn.chunk;
        int[] code = chunk.code();
        int ip = 0;
        int base = 0;

        while (true) {
            int at = ip;
            OpCode op = OpCode.of(code[ip++]);
            switch (op) {
                case CONST -> push(chunk.constant(code[ip++]));
                case LOAD_LOCAL -> push(stack[base + code[ip++]]);
                case STORE_LOCAL -> stack[base + code[ip++]] = stack[--sp];
                case LOAD_GLOBAL -> push(globals[code[ip++]]);
                case STORE_GLOBAL -> globals[code[ip++]] = stack[--sp];
                case ADD -> {
                    Object r = stack[--sp];
                    stack[sp - 1] = Ops.add(stack[sp - 1], r, chunk.line(at), chunk.col(at));
                }
                case SUB -> binary(Ops.sub(lhs(), rhs(), chunk.line(at), chunk.col(at)));
                case MUL -> binary(Ops.mul(lhs(), rhs(), chunk.line(at), chunk.col(at)));
                case DIV -> binary(Ops.div(lhs(), rhs(), chunk.line(at), chunk.col(at)));
                case MOD -> binary(Ops.mod(lhs(), rhs(), chunk.line(at), chunk.col(at)));
                case NEG -> stack[sp - 1] = Ops.neg((Long) stack[sp - 1], chunk.line(at), chunk.col(at));
                case NOT -> stack[sp - 1] = !(Boolean) stack[sp - 1];
                case EQ -> binary(Objects.equals(stack[sp - 2], stack[sp - 1]));
                case NE -> binary(!Objects.equals(stack[sp - 2], stack[sp - 1]));
                case LT -> binary(lhs() < rhs());
                case LE -> binary(lhs() <= rhs());
                case GT -> binary(lhs() > rhs());
                case GE -> binary(lhs() >= rhs());
                case JUMP -> ip = code[ip];
                case JUMP_IF_FALSE -> ip = (Boolean) stack[--sp] ? ip + 1 : code[ip];
                case JUMP_IF_FALSE_KEEP -> ip = (Boolean) stack[sp - 1] ? ip + 1 : code[ip];
                case JUMP_IF_TRUE_KEEP -> ip = (Boolean) stack[sp - 1] ? code[ip] : ip + 1;
                case POP -> sp--;
                case PRINT -> out.print(Interpreter.str(stack[--sp]) + "\n");
                case CALL -> {
                    FunctionProto callee = functions[code[ip++]];
                    if (fp > Interpreter.MAX_APPELS) {
                        throw new LangError("récursion trop profonde dans '" + callee.name + "'", chunk.line(at), chunk.col(at));
                    }
                    frame.ip = ip;
                    frame = new Frame(callee, sp - callee.arity); // les arguments deviennent les premières locales
                    frames[fp++] = frame;
                    reserve(callee.nLocals);
                    Arrays.fill(stack, sp, frame.base + callee.nLocals, null);
                    sp = frame.base + callee.nLocals;
                    chunk = callee.chunk;
                    code = chunk.code();
                    ip = 0;
                    base = frame.base;
                }
                case RETURN, RETURN_VOID -> {
                    Object result = op == OpCode.RETURN ? stack[--sp] : null;
                    sp = frame.base;
                    if (--fp == 0) return; // fin du programme principal
                    frame = frames[fp - 1];
                    push(result);
                    chunk = frame.fn.chunk;
                    code = chunk.code();
                    ip = frame.ip;
                    base = frame.base;
                }
                case ARRAY -> {
                    int n = code[ip++];
                    Object[] array = Arrays.copyOfRange(stack, sp - n, sp);
                    sp -= n;
                    push(array);
                }
                case NEW_ARRAY -> {
                    Object fill = chunk.constant(code[ip++]);
                    Object[] array = new Object[Ops.checkSize((Long) stack[sp - 1], chunk.line(at), chunk.col(at))];
                    Arrays.fill(array, fill); // valeurs immuables (ou tableau vide) : partage sans risque
                    stack[sp - 1] = array;
                }
                case INDEX_GET -> {
                    long i = (Long) stack[--sp];
                    Object[] array = (Object[]) stack[sp - 1];
                    stack[sp - 1] = array[Ops.checkIndex(array.length, i, chunk.line(at), chunk.col(at))];
                }
                case INDEX_SET -> {
                    Object value = stack[--sp];
                    long i = (Long) stack[--sp];
                    Object[] array = (Object[]) stack[--sp];
                    array[Ops.checkIndex(array.length, i, chunk.line(at), chunk.col(at))] = value;
                }
                case LEN -> stack[sp - 1] = Ops.taille(stack[sp - 1]);
                case BUILTIN -> {
                    Builtins.Builtin b = Builtins.ALL.get(code[ip++]);
                    int n = b.params().size();
                    Object[] args = Arrays.copyOfRange(stack, sp - n, sp);
                    sp -= n;
                    push(b.impl().apply(args, chunk.line(at), chunk.col(at)));
                }
            }
        }
    }

    private long lhs() { return (Long) stack[sp - 2]; }

    private long rhs() { return (Long) stack[sp - 1]; }

    /** Remplace les deux opérandes du sommet par le résultat. */
    private void binary(Object result) {
        stack[sp - 2] = result;
        sp--;
    }

    private void push(Object v) {
        if (sp == stack.length) stack = Arrays.copyOf(stack, sp * 2);
        stack[sp++] = v;
    }

    private void reserve(int n) {
        if (sp + n >= stack.length) stack = Arrays.copyOf(stack, Math.max(stack.length * 2, sp + n + 1));
    }
}
