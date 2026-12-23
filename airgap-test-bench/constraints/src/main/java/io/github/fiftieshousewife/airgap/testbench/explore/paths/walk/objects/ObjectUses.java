package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.objects;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.ClassIndex;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Flow;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.SourceValue;

/**
 * Whether a method may change some objects, by what it does with each value made from them. A value is made from an
 * object where it is the object, a copy of it, a local holding it, or what a call on it or given it returns, which may
 * be the object or wrap it where it returns an object. A method only reads the objects where each call on one is a
 * constructor's or one of the calls on a collection, a map or a text that only read it, each call of the application's
 * methods given one only reads its parameter, and none is stored in a field or an array, returned, or captured by a
 * lambda. A method that can't be read may change them.
 */
public final class ObjectUses {

    private static final Set<String> READS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList("contains",
            "containsKey", "containsValue", "containsAll", "get", "getOrDefault", "size", "isEmpty", "indexOf",
            "lastIndexOf", "equals", "hashCode", "toString", "length", "charAt", "stream", "toArray", "hasNext",
            "next", "name", "ordinal", "getClass", "compareTo")));
    private final Flow flow;
    private final ParameterUses parameters;

    /** @param flow the method's flow, analysed */
    public ObjectUses(final ClassIndex classes, final Flow flow) {
        this(flow, new ParameterUses(classes, 0));
    }

    ObjectUses(final Flow flow, final ParameterUses parameters) {
        this.flow = flow;
        this.parameters = parameters;
    }

    /**
     * @return the instructions the value is made from: each new object, static read, call and parameter's load, and
     *     -1 where it is made from more steps back than are followed, taken as made from any object
     */
    public Set<Integer> origins(final SourceValue v) {
        return new Origins(flow).of(v);
    }

    /** @return whether an instruction but those allowed may change an object one of the instructions given makes */
    public boolean changes(final Set<Integer> objects, final Set<Integer> allowed) {
        return IntStream.range(0, flow.method().instructions.size())
                .filter(flow::isLive)
                .filter(j -> !allowed.contains(j))
                .anyMatch(j -> changesAt(j, objects));
    }

    private boolean changesAt(final int j, final Set<Integer> objects) {
        final AbstractInsnNode in = flow.method().instructions.get(j);
        if (in instanceof MethodInsnNode) {
            return changesByCall(j, (MethodInsnNode) in, objects);
        }
        if (in instanceof InvokeDynamicInsnNode) {
            return IntStream.range(0, Type.getArgumentTypes(((InvokeDynamicInsnNode) in).desc).length)
                    .anyMatch(d -> isFrom(j, d, objects));
        }
        return Arrays.stream(changed(in.getOpcode())).anyMatch(d -> isFrom(j, d, objects));
    }

    // The operands an instruction changes or lets go of, by their place below the top of the stack: a field's object
    // and the value stored in it, an array and the value stored in it, a static field's value, a value returned
    private static int[] changed(final int opcode) {
        if (opcode == Opcodes.PUTFIELD) {
            return new int[] {0, 1};
        }
        if (isArrayStore(opcode)) {
            return new int[] {0, 2};
        }
        return opcode == Opcodes.PUTSTATIC || opcode == Opcodes.ARETURN ? new int[] {0} : new int[0];
    }

    private static boolean isArrayStore(final int opcode) {
        return opcode >= Opcodes.IASTORE && opcode <= Opcodes.SASTORE;
    }

    private boolean changesByCall(final int j, final MethodInsnNode call, final Set<Integer> objects) {
        final int args = Type.getArgumentTypes(call.desc).length;
        final boolean onReceiver = call.getOpcode() != Opcodes.INVOKESTATIC && isFrom(j, args, objects);
        if (onReceiver && !"<init>".equals(call.name) && !READS.contains(call.name)) {
            return true;
        }
        return IntStream.range(0, args)
                .filter(d -> isFrom(j, d, objects))
                .anyMatch(d -> !parameters.onlyRead(call, args - 1 - d));
    }

    // The loads of the parameter in its slot, where nothing else was stored there first
    Set<Integer> loadsOf(final int slot) {
        final Set<Integer> out = new HashSet<>();
        IntStream.range(0, flow.method().instructions.size())
                .filter(flow::isLive)
                .filter(i -> flow.method().instructions.get(i).getOpcode() == Opcodes.ALOAD
                        && ((VarInsnNode) flow.method().instructions.get(i)).var == slot)
                .forEach(i -> out.addAll(new Origins(flow).ofLoad(i)));
        return out;
    }

    private boolean isFrom(final int j, final int below, final Set<Integer> objects) {
        return origins(Origins.top(flow, j, below)).stream().anyMatch(o -> o == Origins.UNKNOWN || objects.contains(o));
    }
}
