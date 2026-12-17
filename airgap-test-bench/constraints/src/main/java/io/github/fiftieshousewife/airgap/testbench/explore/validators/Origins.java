package io.github.fiftieshousewife.airgap.testbench.explore.validators;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceInterpreter;
import org.objectweb.asm.tree.analysis.SourceValue;

/**
 * Where each value on one method's stack came from (see {@link Origin}), from ASM's analysis of the instructions that
 * made it: a local followed back to what was stored in it, a copy or cast to what it copied, a parse or a list of an
 * array to what it was given, any other call on a value to that value. A getter, or a call passed a text first, such
 * as get("name"), reads a value by that name, unless it also takes a value read by a name, as a lookup does.
 */
public final class Origins {

    private static final int MOST_STEPS = 12;
    private static final List<String> PASSED_ON = Arrays.asList("valueOf", "parseInt", "parseLong", "parseDouble",
            "asList");
    private final MethodNode method;
    private final NamedReads reads;
    private final List<Frame<SourceValue>> frames = new ArrayList<>();
    private final Map<Integer, Integer> parameters = new HashMap<>();

    /** @param owner the internal name of {@code method}'s class */
    public Origins(final String owner, final MethodNode method) {
        this(owner, method, false);
    }

    private Origins(final String owner, final MethodNode method, final boolean gettersOnTheBody) {
        this.method = method;
        this.reads = new NamedReads(this, gettersOnTheBody);
        try {
            frames.addAll(Arrays.asList(new Analyzer<>(new SourceInterpreter()).analyze(owner, method)));
        } catch (AnalyzerException unreadable) {
            frames.clear();
        }
        int slot = (method.access & Opcodes.ACC_STATIC) == 0 ? 1 : 0;
        final Type[] types = Type.getArgumentTypes(method.desc);
        for (int at = 0; at < types.length; at++) {
            parameters.put(slot, at);
            slot += types[at].getSize();
        }
    }

    /**
     * @param owner the internal name of the method's class
     * @param method the method, with its code
     * @return the origins of its values, a getter reading the body only when called on a value read from it: one
     *     called on a parameter stays the parameter, through the getter, until what the parameter was passed is known
     */
    public static Origins gettersOnTheBody(final String owner, final MethodNode method) {
        return new Origins(owner, method, true);
    }

    /** @return where the value {@code fromTop} places down the stack as {@code at} runs came from, 0 its top */
    public Origin onStack(final AbstractInsnNode at, final int fromTop) {
        return onStack(at, fromTop, 0);
    }
    /** @return the instruction that put the value {@code fromTop} places down the stack as {@code at} runs, if any */
    public Optional<AbstractInsnNode> source(final AbstractInsnNode at, final int fromTop) {
        final Frame<SourceValue> frame = frameAt(at);
        return frame == null || frame.getStackSize() <= fromTop ? Optional.empty()
                : frame.getStack(frame.getStackSize() - 1 - fromTop).insns.stream().findFirst();
    }

    Origin onStack(final AbstractInsnNode at, final int fromTop, final int steps) {
        final Optional<AbstractInsnNode> made = source(at, fromTop);
        if (steps > MOST_STEPS || !made.isPresent()) {
            return Origin.checked();
        }
        return typed(made.get(), from(made.get(), steps + 1));
    }

    // The origin, with the type the instruction that gave the value declares for it, where it declares one: the
    // nearest declaration to the value's use is the one that holds
    private static Origin typed(final AbstractInsnNode made, final Origin origin) {
        return DeclaredTypes.of(made).map(type -> origin.toBuilder().type(type).build()).orElse(origin);
    }

    private Origin from(final AbstractInsnNode made, final int steps) {
        if (made instanceof VarInsnNode) {
            return loaded((VarInsnNode) made, steps);
        }
        if (made instanceof MethodInsnNode) {
            return called((MethodInsnNode) made, steps);
        }
        if (isCopy(made)) {
            return onStack(made, 0, steps);
        }
        return made.getOpcode() == Opcodes.ANEWARRAY ? Origin.builder().array(made).build()
                : WrittenConstants.of(made).map(text -> Origin.builder().constant(text).build())
                        .orElseGet(() -> OwnFields.of(this, made, method));
    }

    private Origin loaded(final VarInsnNode load, final int steps) {
        final Integer parameter = parameters.get(load.var);
        if (parameter != null) {
            return Origin.builder().parameter(parameter)
                    .type(Type.getArgumentTypes(method.desc)[parameter].getDescriptor())
                    .build();
        }
        return stored(load).map(store -> onStack(store, 0, steps)).orElseGet(Origin::checked);
    }

    // The instruction that stored the value a load reads from its local
    private Optional<AbstractInsnNode> stored(final VarInsnNode load) {
        final Frame<SourceValue> frame = frameAt(load);
        return frame == null ? Optional.empty() : frame.getLocal(load.var).insns.stream()
                .filter(store -> store.getOpcode() >= Opcodes.ISTORE && store.getOpcode() <= Opcodes.ASTORE)
                .findFirst();
    }

    private Origin called(final MethodInsnNode call, final int steps) {
        return EqualityCalls.is(call) ? EqualityCalls.of(this, call, steps) : invoked(call, steps);
    }

    private Origin invoked(final MethodInsnNode call, final int steps) {
        final int arguments = Type.getArgumentTypes(call.desc).length;
        if (call.getOpcode() == Opcodes.INVOKESTATIC) {
            return arguments > 0 && PASSED_ON.contains(call.name)
                    ? onStack(call, arguments - 1, steps).through(call.name) : Origin.checked();
        }
        if (reads.isLookupBy(call, arguments, steps)) {
            return Origin.checked();
        }
        return reads.of(call, arguments, steps).orElseGet(() -> onStack(call, arguments, steps).through(call.name));
    }

    private static boolean isCopy(final AbstractInsnNode made) {
        return made.getOpcode() == Opcodes.DUP || made.getOpcode() == Opcodes.CHECKCAST;
    }

    private Frame<SourceValue> frameAt(final AbstractInsnNode at) {
        final int index = method.instructions.indexOf(at);
        return index < 0 || index >= frames.size() ? null : frames.get(index);
    }
}
