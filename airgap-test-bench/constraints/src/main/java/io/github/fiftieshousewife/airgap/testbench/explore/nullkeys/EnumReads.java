package io.github.fiftieshousewife.airgap.testbench.explore.nullkeys;

import java.util.AbstractMap;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

/**
 * The names a method reads a value by and turns into a class's constant: the value passed with a constant class to a
 * lookup taking a Class and a String, such as Enum.valueOf or Guava's Enums.getIfPresent, or to a class's own
 * valueOf, or used as a place among an enum's constants. Whether the class is an enum is left to the reader of its
 * class file (see CodeValues).
 */
public final class EnumReads {

    private static final String CLASS = "Ljava/lang/Class;";
    private static final String STRING = "Ljava/lang/String;";

    private EnumReads() {
    }

    // Each name, by the last part of its path, with the internal name of the class it is turned into
    static Map<String, String> in(final String owner, final MethodNode method) {
        final Map<String, String> reads = new LinkedHashMap<>();
        if (calls(method).stream().anyMatch(EnumReads::mayLookUp)) {
            final ValueSources sources = new ValueSources(owner, method);
            calls(method).stream().filter(EnumReads::mayLookUp).map(call -> lookup(sources, call))
                    .forEach(read -> read.ifPresent(entry -> reads.putIfAbsent(entry.getKey(), entry.getValue())));
        }
        return reads;
    }

    /**
     * @param owner the internal name of the method's class, with slashes, so a read of its own fields is followed
     * @param method a method of that class, its frames read for each array load
     * @return each name, by the last part of its path, the method reads a value by and takes the constant at that
     *     place among an enum's values() by, as {@code Type.values()[request.getType()]} does, with the enum's
     *     internal name
     */
    public static Map<String, String> byPlace(final String owner, final MethodNode method) {
        final Map<String, String> reads = new LinkedHashMap<>();
        final List<AbstractInsnNode> loads = StreamSupport.stream(method.instructions.spliterator(), false)
                .filter(each -> each.getOpcode() == Opcodes.AALOAD).collect(Collectors.toList());
        if (!loads.isEmpty()) {
            final ValueSources sources = new ValueSources(owner, method);
            loads.forEach(load -> placeRead(sources, load).ifPresent(entry -> reads.putIfAbsent(entry.getKey(),
                    entry.getValue())));
        }
        return reads;
    }

    private static Optional<Map.Entry<String, String>> placeRead(final ValueSources sources,
            final AbstractInsnNode load) {
        final Frame<SourceValue> frame = sources.frameOf(load);
        if (frame == null || frame.getStackSize() < 2) {
            return Optional.empty();
        }
        final String type = valuesOf(frame.getStack(frame.getStackSize() - 2));
        final String name = type.isEmpty() ? "" : bodyPath(sources, frame.getStack(frame.getStackSize() - 1));
        return name.isEmpty() ? Optional.empty()
                : Optional.of(new AbstractMap.SimpleEntry<>(name.substring(name.lastIndexOf('.') + 1), type));
    }

    // The path a value was read by from one of the method's parameters; empty for any other value
    private static String bodyPath(final ValueSources sources, final SourceValue value) {
        return Parameters.readFrom(sources, value, 0) ? sources.pathOf(value) : "";
    }

    // The class whose values() made the array, if a call of it did
    private static String valuesOf(final SourceValue array) {
        final AbstractInsnNode made = array.insns.size() == 1 ? array.insns.iterator().next() : null;
        return made instanceof MethodInsnNode && isValues((MethodInsnNode) made) ? ((MethodInsnNode) made).owner : "";
    }

    private static boolean isValues(final MethodInsnNode call) {
        return call.getOpcode() == Opcodes.INVOKESTATIC && "values".equals(call.name)
                && call.desc.equals("()[L" + call.owner + ";");
    }

    private static List<MethodInsnNode> calls(final MethodNode method) {
        return StreamSupport.stream(method.instructions.spliterator(), false)
                .filter(MethodInsnNode.class::isInstance).map(MethodInsnNode.class::cast)
                .collect(Collectors.toList());
    }

    private static boolean mayLookUp(final MethodInsnNode call) {
        return isOwnValueOf(call) || call.desc.contains(CLASS) && call.desc.contains(STRING);
    }

    private static boolean isOwnValueOf(final MethodInsnNode call) {
        return call.getOpcode() == Opcodes.INVOKESTATIC && "valueOf".equals(call.name)
                && call.desc.equals("(" + STRING + ")L" + call.owner + ";");
    }

    // A lookup by name: a call taking no name, such as one given only a class, looks up nothing
    private static Optional<Map.Entry<String, String>> lookup(final ValueSources sources, final MethodInsnNode call) {
        final Frame<SourceValue> frame = sources.frameOf(call);
        return frame == null || !argumentsOf(call).contains(STRING) ? Optional.empty() : named(sources, call, frame);
    }

    private static List<String> argumentsOf(final MethodInsnNode call) {
        return Arrays.stream(Type.getArgumentTypes(call.desc)).map(Type::getDescriptor).collect(Collectors.toList());
    }

    private static Optional<Map.Entry<String, String>> named(final ValueSources sources, final MethodInsnNode call,
            final Frame<SourceValue> frame) {
        final List<String> arguments = argumentsOf(call);
        final int first = frame.getStackSize() - arguments.size();
        final String type = isOwnValueOf(call) ? call.owner : classConstant(frame, first, arguments.indexOf(CLASS));
        final String name = type.isEmpty() ? "" : sources.pathOf(frame.getStack(first + arguments.indexOf(STRING)));
        return name.isEmpty() ? Optional.empty()
                : Optional.of(new AbstractMap.SimpleEntry<>(name.substring(name.lastIndexOf('.') + 1), type));
    }

    // The internal name of the class a constant class argument holds; empty if the argument isn't a constant
    private static String classConstant(final Frame<SourceValue> frame, final int first, final int at) {
        final SourceValue value = frame.getStack(first + at);
        final AbstractInsnNode made = value.insns.size() == 1 ? value.insns.iterator().next() : null;
        return made instanceof LdcInsnNode && ((LdcInsnNode) made).cst instanceof Type
                ? ((Type) ((LdcInsnNode) made).cst).getInternalName() : "";
    }
}
