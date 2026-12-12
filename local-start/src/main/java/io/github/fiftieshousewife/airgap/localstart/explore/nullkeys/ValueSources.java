package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceInterpreter;
import org.objectweb.asm.tree.analysis.SourceValue;

// Where each value in one method came from (see NullKeys), from ASM's analysis of the instructions that made each
// value on the stack and in each local; a method that can't be analysed reads nothing
final class ValueSources {

    private static final int MOST_STEPS = 8;
    private static final String[] JSON_TYPES_BY_SORT = {"string", "boolean", "integer", "integer", "integer",
        "integer", "number", "integer", "number"};

    private final MethodNode method;
    private final List<Frame<SourceValue>> frames = new ArrayList<>();

    ValueSources(final String owner, final MethodNode method) {
        this.method = method;
        try {
            frames.addAll(Arrays.asList(new Analyzer<>(new SourceInterpreter()).analyze(owner, method)));
        } catch (AnalyzerException unreadable) {
            frames.clear();
        }
    }

    // The names of each value a call on the line is made on, with the JSON type of what the call returns
    Map<String, String> keysAt(final int line) {
        final Map<String, String> keys = new LinkedHashMap<>();
        for (final AbstractInsnNode each : onLine(line)) {
            receiver(each).map(value -> path(value, 0)).filter(path -> !path.isEmpty())
                    .ifPresent(path -> keys.putIfAbsent(path, jsonType(((MethodInsnNode) each).desc)));
        }
        return keys;
    }

    // The JSON type of a method's return, by ASM's sort: void, boolean, char, byte, short, int, float, long, double
    private static String jsonType(final String descriptor) {
        final int sort = Type.getReturnType(descriptor).getSort();
        return sort < JSON_TYPES_BY_SORT.length ? JSON_TYPES_BY_SORT[sort] : "string";
    }

    private List<AbstractInsnNode> onLine(final int line) {
        final List<AbstractInsnNode> on = new ArrayList<>();
        int current = -1;
        for (final AbstractInsnNode each : method.instructions) {
            if (each instanceof LineNumberNode) {
                current = ((LineNumberNode) each).line;
            } else if (current == line && each.getOpcode() >= 0) {
                on.add(each);
            }
        }
        return on;
    }

    // The value an instance call is made on, which was null if the call threw
    private Optional<SourceValue> receiver(final AbstractInsnNode each) {
        final Frame<SourceValue> frame = frameOf(each);
        if (!(each instanceof MethodInsnNode) || each.getOpcode() == Opcodes.INVOKESTATIC || frame == null) {
            return Optional.empty();
        }
        return Optional.of(frame.getStack(firstArgument(frame, (MethodInsnNode) each) - 1));
    }

    // The longest path of names any instruction that made the value gives
    private String path(final SourceValue value, final int steps) {
        return steps > MOST_STEPS ? "" : value.insns.stream().map(made -> pathFrom(made, steps + 1))
                .max(Comparator.comparingInt(String::length)).orElse("");
    }

    private String pathFrom(final AbstractInsnNode made, final int steps) {
        if (made instanceof MethodInsnNode) {
            return called((MethodInsnNode) made, steps);
        }
        final Frame<SourceValue> frame = frameOf(made);
        if (frame == null) {
            return "";
        }
        if (made.getOpcode() == Opcodes.ALOAD) {
            return stored(frame.getLocal(((VarInsnNode) made).var), steps);
        }
        return made.getOpcode() == Opcodes.CHECKCAST ? path(top(frame), steps) : "";
    }

    // The longest path of the values stored in a local
    private String stored(final SourceValue local, final int steps) {
        return local.insns.stream().map(this::frameOf).filter(Objects::nonNull).map(store -> path(top(store), steps))
                .max(Comparator.comparingInt(String::length)).orElse("");
    }

    // The names of the value a call was made on, then the text the call was passed
    private String called(final MethodInsnNode call, final int steps) {
        final Frame<SourceValue> frame = frameOf(call);
        if (frame == null) {
            return "";
        }
        final int first = firstArgument(frame, call);
        final String outer = call.getOpcode() == Opcodes.INVOKESTATIC ? "" : path(frame.getStack(first - 1), steps);
        final String own = IntStream.range(first, frame.getStackSize()).mapToObj(frame::getStack)
                .map(ValueSources::text).filter(text -> !text.isEmpty()).collect(Collectors.joining("."));
        return outer.isEmpty() || own.isEmpty() ? outer + own : outer + "." + own;
    }

    private static String text(final SourceValue value) {
        final AbstractInsnNode made = value.insns.size() == 1 ? value.insns.iterator().next() : null;
        return made instanceof LdcInsnNode && ((LdcInsnNode) made).cst instanceof String
                ? (String) ((LdcInsnNode) made).cst : "";
    }

    private static int firstArgument(final Frame<SourceValue> frame, final MethodInsnNode call) {
        return frame.getStackSize() - Type.getArgumentTypes(call.desc).length;
    }

    private static SourceValue top(final Frame<SourceValue> frame) {
        return frame.getStack(frame.getStackSize() - 1);
    }

    private Frame<SourceValue> frameOf(final AbstractInsnNode each) {
        final int at = method.instructions.indexOf(each);
        return at < frames.size() ? frames.get(at) : null;
    }
}
