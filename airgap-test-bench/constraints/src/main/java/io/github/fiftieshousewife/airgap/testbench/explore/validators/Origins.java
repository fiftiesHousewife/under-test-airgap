package io.github.fiftieshousewife.airgap.testbench.explore.validators;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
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
    private static final Pattern GETTER = Pattern.compile("(?:get|is)([A-Z]\\w*)");
    private final MethodNode method;
    private final List<Frame<SourceValue>> frames = new ArrayList<>();
    private final Map<Integer, Integer> parameters = new HashMap<>();

    /**
     * @param owner the internal name of the method's class
     * @param method the method, with its code
     */
    public Origins(final String owner, final MethodNode method) {
        this.method = method;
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

    private Origin onStack(final AbstractInsnNode at, final int fromTop, final int steps) {
        final Optional<AbstractInsnNode> made = source(at, fromTop);
        return steps > MOST_STEPS || !made.isPresent() ? Origin.checked() : from(made.get(), steps + 1);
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
            return Origin.builder().parameter(parameter).build();
        }
        final Frame<SourceValue> frame = frameAt(load);
        return frame == null ? Origin.checked() : frame.getLocal(load.var).insns.stream()
                .filter(store -> store.getOpcode() >= Opcodes.ISTORE && store.getOpcode() <= Opcodes.ASTORE)
                .findFirst().map(store -> onStack(store, 0, steps)).orElseGet(Origin::checked);
    }

    private Origin called(final MethodInsnNode call, final int steps) {
        final int arguments = Type.getArgumentTypes(call.desc).length;
        if (call.getOpcode() == Opcodes.INVOKESTATIC) {
            return arguments > 0 && PASSED_ON.contains(call.name)
                    ? onStack(call, arguments - 1, steps).through(call.name) : Origin.checked();
        }
        if (isLookupBy(call, arguments, steps)) {
            return Origin.checked();
        }
        return readBy(call, arguments).map(name -> Origin.builder().path(name).build())
                .orElseGet(() -> onStack(call, arguments, steps).through(call.name));
    }

    // The name a call reads its value by: a getter's property, a JDK class's such as isEmpty left out, or the text it
    // is passed first
    private Optional<String> readBy(final MethodInsnNode call, final int arguments) {
        final Matcher getter = GETTER.matcher(call.name);
        if (arguments == 0) {
            final String named = getter.matches() && !call.owner.startsWith("java/") ? getter.group(1) : "";
            return named.isEmpty() ? Optional.empty()
                    : Optional.of(named.substring(0, 1).toLowerCase(Locale.ROOT) + named.substring(1));
        }
        return source(call, arguments - 1).filter(LdcInsnNode.class::isInstance)
                .map(written -> ((LdcInsnNode) written).cst).filter(String.class::isInstance).map(String.class::cast);
    }

    // Whether a call passed a text first also takes a value read by a name, as a repository's find("Purposes", id)
    // does: what it gives is a row found by that value, not a value the request was read for
    private boolean isLookupBy(final MethodInsnNode call, final int arguments, final int steps) {
        for (int place = 0; place < arguments - 1; place++) {
            if (!onStack(call, place, steps).getPath().isEmpty()) {
                return readBy(call, arguments).isPresent();
            }
        }
        return false;
    }

    private static boolean isCopy(final AbstractInsnNode made) {
        return made.getOpcode() == Opcodes.DUP || made.getOpcode() == Opcodes.CHECKCAST;
    }

    private Frame<SourceValue> frameAt(final AbstractInsnNode at) {
        final int index = method.instructions.indexOf(at);
        return index < 0 || index >= frames.size() ? null : frames.get(index);
    }
}
