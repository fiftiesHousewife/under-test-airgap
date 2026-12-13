package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.AbstractMap;
import java.util.ArrayList;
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
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceValue;

// The names a method reads a value by and compares with text: the value passed with a constant string to a call of
// two values that returns true or false, as equals, equalsIgnoreCase or a helper such as is(command, "start") is,
// static or called on the class's own instance.
// The name is the one a framework binds the method's parameter by, or the path the value was read by
final class TextComparisons {

    private TextComparisons() {
    }

    // Each name, by the last part of its path, with the texts it is compared with, in the order the code compares them
    static Map<String, List<String>> in(final ClassNode owner, final MethodNode method) {
        final Map<String, List<String>> compared = new LinkedHashMap<>();
        final List<MethodInsnNode> calls = StreamSupport.stream(method.instructions.spliterator(), false)
                .filter(MethodInsnNode.class::isInstance).map(MethodInsnNode.class::cast)
                .filter(TextComparisons::comparesTwo).collect(Collectors.toList());
        if (!calls.isEmpty()) {
            final ValueSources sources = new ValueSources(owner.name, method);
            calls.forEach(call -> comparison(owner, sources, call).ifPresent(found -> compared
                    .computeIfAbsent(found.getKey(), ignored -> new ArrayList<>()).add(found.getValue())));
        }
        compared.replaceAll((ignored, texts) -> texts.stream().distinct().collect(Collectors.toList()));
        return compared;
    }

    // A call returning true or false from two objects: the one it is called on and its argument, or two arguments, as
    // a helper of the class's own is called on the class
    private static boolean comparesTwo(final MethodInsnNode call) {
        final Type[] arguments = Type.getArgumentTypes(call.desc);
        final int values = arguments.length + (call.getOpcode() == Opcodes.INVOKESTATIC ? 0 : 1);
        return Type.getReturnType(call.desc).equals(Type.BOOLEAN_TYPE) && (values == 2 || arguments.length == 2)
                && Arrays.stream(arguments).allMatch(argument -> argument.getSort() == Type.OBJECT);
    }

    private static Optional<Map.Entry<String, String>> comparison(final ClassNode owner, final ValueSources sources,
            final MethodInsnNode call) {
        final Frame<SourceValue> frame = sources.frameOf(call);
        if (frame == null) {
            return Optional.empty();
        }
        final SourceValue first = frame.getStack(frame.getStackSize() - 2);
        final SourceValue second = frame.getStack(frame.getStackSize() - 1);
        final Optional<String> text = textOf(first).map(Optional::of).orElseGet(() -> textOf(second));
        final SourceValue other = textOf(first).isPresent() ? second : first;
        return text.flatMap(constant -> nameOf(owner, sources, other)
                .map(name -> new AbstractMap.SimpleEntry<>(name, constant)));
    }

    private static Optional<String> textOf(final SourceValue value) {
        final AbstractInsnNode made = value.insns.size() == 1 ? value.insns.iterator().next() : null;
        return made instanceof LdcInsnNode && ((LdcInsnNode) made).cst instanceof String
                ? Optional.of((String) ((LdcInsnNode) made).cst) : Optional.empty();
    }

    // The name a framework binds the parameter the value came in by, or binds the parameter a method of the class
    // passes on to it, else the last part of the path it was read by
    private static Optional<String> nameOf(final ClassNode owner, final ValueSources sources, final SourceValue value) {
        final Optional<String> bound = Parameters.of(sources, value)
                .flatMap(parameter -> ParameterNames.boundOrPassedOn(owner, sources.node(), parameter));
        if (bound.isPresent()) {
            return bound;
        }
        final String path = sources.pathOf(value);
        return path.isEmpty() ? Optional.empty() : Optional.of(path.substring(path.lastIndexOf('.') + 1));
    }
}
