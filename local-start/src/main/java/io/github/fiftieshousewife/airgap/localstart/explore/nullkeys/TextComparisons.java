package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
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
        return in(owner, method, true);
    }

    // With texts, as above; else each name compared with a value that isn't a constant, as a code the application
    // made and holds is compared with the one a request sends, each with no texts
    static Map<String, List<String>> in(final ClassNode owner, final MethodNode method, final boolean texts) {
        final ValueSources sources = new ValueSources(owner.name, method);
        return grouped(comparisons(sources, texts).stream().map(found -> nameOf(owner, sources, found.getKey())
                .map(name -> new AbstractMap.SimpleEntry<>(name, found.getValue()))));
    }

    // Each parameter, from 0, the method compares with texts, with the texts, as a service compares a value its
    // caller read and passed it
    static Map<Integer, List<String>> byParameter(final ClassNode owner, final MethodNode method,
            final boolean texts) {
        final ValueSources sources = new ValueSources(owner.name, method);
        return grouped(comparisons(sources, texts).stream().map(found -> Parameters.of(sources, found.getKey())
                .map(parameter -> new AbstractMap.SimpleEntry<>(parameter, found.getValue()))));
    }

    // The name the caller gives each value it passes, by the parameter's place from 0, to a call of a method of the
    // called one's name taking as many values, as a resource reads a value by its name and passes it to a service
    // through an interface; read with what the methods it calls show, as a getter of a body bound to an object does
    static Map<Integer, String> passedTo(final ClassNode owner, final ValueSources sources, final MethodNode called) {
        final MethodNode caller = sources.node();
        final int taken = Type.getArgumentTypes(called.desc).length;
        final Map<Integer, String> names = new LinkedHashMap<>();
        calls(caller).filter(call -> call.name.equals(called.name) && Type.getArgumentTypes(call.desc).length == taken)
                .map(sources::frameOf).filter(Objects::nonNull).forEach(frame -> IntStream.range(0, taken)
                        .forEach(at -> nameOf(owner, sources, frame.getStack(frame.getStackSize() - taken + at))
                                .ifPresent(name -> names.putIfAbsent(at, name))));
        return names;
    }

    private static <K> Map<K, List<String>> grouped(final Stream<Optional<Map.Entry<K, String>>> found) {
        final Map<K, List<String>> compared = new LinkedHashMap<>();
        found.filter(Optional::isPresent).map(Optional::get).forEach(each -> compared
                .computeIfAbsent(each.getKey(), ignored -> new ArrayList<>()).add(each.getValue()));
        compared.replaceAll((ignored, texts) -> texts.stream().filter(Objects::nonNull).distinct()
                .collect(Collectors.toList()));
        return compared;
    }

    // Each value compared with a text, with the text; or each of two values compared with neither a text, with null
    private static List<Map.Entry<SourceValue, String>> comparisons(final ValueSources sources, final boolean texts) {
        return calls(sources.node()).filter(TextComparisons::comparesTwo).map(sources::frameOf)
                .filter(Objects::nonNull).flatMap(frame -> texts ? comparison(frame) : bothValues(frame))
                .collect(Collectors.toList());
    }

    private static Stream<Map.Entry<SourceValue, String>> bothValues(final Frame<SourceValue> frame) {
        final SourceValue first = frame.getStack(frame.getStackSize() - 2);
        final SourceValue second = frame.getStack(frame.getStackSize() - 1);
        return textOf(first).isPresent() || textOf(second).isPresent() ? Stream.empty()
                : Stream.of(new AbstractMap.SimpleEntry<>(first, null), new AbstractMap.SimpleEntry<>(second, null));
    }

    private static Stream<MethodInsnNode> calls(final MethodNode method) {
        return StreamSupport.stream(method.instructions.spliterator(), false)
                .filter(MethodInsnNode.class::isInstance).map(MethodInsnNode.class::cast);
    }

    // A call returning true or false from two objects: the one it is called on and its argument, or two arguments, as
    // a helper of the class's own is called on the class
    private static boolean comparesTwo(final MethodInsnNode call) {
        final Type[] arguments = Type.getArgumentTypes(call.desc);
        final int values = arguments.length + (call.getOpcode() == Opcodes.INVOKESTATIC ? 0 : 1);
        return Type.getReturnType(call.desc).equals(Type.BOOLEAN_TYPE) && (values == 2 || arguments.length == 2)
                && Arrays.stream(arguments).allMatch(argument -> argument.getSort() == Type.OBJECT);
    }

    private static Stream<Map.Entry<SourceValue, String>> comparison(final Frame<SourceValue> frame) {
        final SourceValue first = frame.getStack(frame.getStackSize() - 2);
        final SourceValue second = frame.getStack(frame.getStackSize() - 1);
        final Optional<String> text = textOf(first).map(Optional::of).orElseGet(() -> textOf(second));
        final SourceValue other = textOf(first).isPresent() ? second : first;
        return text.map(constant -> Stream.<Map.Entry<SourceValue, String>>of(new AbstractMap.SimpleEntry<>(other,
                constant))).orElseGet(Stream::empty);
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
