package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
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

    private final MethodNode method;
    private final List<Frame<SourceValue>> frames = new ArrayList<>();
    private final Called calls;

    ValueSources(final String owner, final MethodNode method) {
        this(owner, method, Called.none());
    }

    // With what each method it calls shows of the names it reads (see Called)
    ValueSources(final String owner, final MethodNode method, final Called called) {
        this.method = method;
        this.calls = called;
        try {
            frames.addAll(Arrays.asList(new Analyzer<>(new SourceInterpreter()).analyze(owner, method)));
        } catch (AnalyzerException unreadable) {
            frames.clear();
        }
    }

    // The names of each value that may have been null a call on the line is made on, with the JSON type it returns
    Map<String, String> keysAt(final int line, final Predicate<SourceValue> nulled) {
        final Map<String, String> keys = new LinkedHashMap<>();
        for (final AbstractInsnNode each : Instructions.onLine(method, line)) {
            receiver(each).filter(nulled).map(value -> path(value, 0)).filter(path -> !path.isEmpty())
                    .ifPresent(path -> keys.putIfAbsent(path, JsonTypes.returnedBy(((MethodInsnNode) each).desc)));
        }
        return keys;
    }

    // The value an instance call is made on, which was null if the call threw
    Optional<SourceValue> receiver(final AbstractInsnNode each) {
        final Frame<SourceValue> frame = frameOf(each);
        if (!(each instanceof MethodInsnNode) || each.getOpcode() == Opcodes.INVOKESTATIC || frame == null) {
            return Optional.empty();
        }
        return Optional.of(frame.getStack(Instructions.firstArgument(frame, ((MethodInsnNode) each).desc) - 1));
    }

    MethodNode node() {
        return method;
    }

    // The names a value was read by, joined with dots; empty if none
    String pathOf(final SourceValue value) {
        return path(value, 0);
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
        return made.getOpcode() == Opcodes.CHECKCAST ? path(Instructions.top(frame), steps) : "";
    }

    // The longest path of the values stored in a local
    private String stored(final SourceValue local, final int steps) {
        return local.insns.stream().map(this::frameOf).filter(Objects::nonNull)
                .map(store -> path(Instructions.top(store), steps))
                .max(Comparator.comparingInt(String::length)).orElse("");
    }

    // The names of the value a call was made on, then the text the call was passed
    private String called(final MethodInsnNode call, final int steps) {
        final Frame<SourceValue> frame = frameOf(call);
        return frame == null ? "" : calls.property(call).map(property -> joined(path(Instructions.top(frame), steps),
                property)).orElseGet(() -> called(call, frame, steps));
    }

    private String called(final MethodInsnNode call, final Frame<SourceValue> frame, final int steps) {
        final int first = Instructions.firstArgument(frame, call.desc);
        final List<SourceValue> arguments = IntStream.range(first, frame.getStackSize()).mapToObj(frame::getStack)
                .collect(Collectors.toList());
        final String own = arguments.stream().map(Instructions::text).filter(text -> !text.isEmpty())
                .collect(Collectors.joining("."));
        final String outer = call.getOpcode() == Opcodes.INVOKESTATIC ? "" : path(frame.getStack(first - 1), steps);
        return outer.isEmpty() && own.isEmpty() ? orReturned(longest(arguments, steps), call) : joined(outer, own);
    }

    private static String joined(final String outer, final String own) {
        if (outer.isEmpty() || own.isEmpty()) {
            return outer + own;
        }
        return outer + "." + own;
    }

    private String orReturned(final String path, final MethodInsnNode call) {
        return path.isEmpty() ? calls.returned(call) : path;
    }

    // The longest path of the values the method returns
    String returnedPath() {
        return longest(StreamSupport.stream(method.instructions.spliterator(), false)
                .filter(each -> each.getOpcode() == Opcodes.ARETURN).map(this::frameOf).filter(Objects::nonNull)
                .map(Instructions::top).collect(Collectors.toList()), 0);
    }

    // A call on nothing named and passed no text, such as a helper reading a value as text, keeps its argument's names
    private String longest(final List<SourceValue> values, final int steps) {
        return values.stream().map(value -> path(value, steps)).max(Comparator.comparingInt(String::length)).orElse("");
    }

    Frame<SourceValue> frameOf(final AbstractInsnNode each) {
        final int at = method.instructions.indexOf(each);
        return at < frames.size() ? frames.get(at) : null;
    }
}
