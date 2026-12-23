package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The local slots of a handler's parameters that a path's variables are bound to, each with the variable's name: the
 * annotation's value or name, else the parameter's own name, as a framework binds a variable to a parameter of its
 * name. The annotation may be on the handler or on a method it implements, as {@link Declarations} lists them.
 */
public final class PathSlots {

    private static final Pattern BINDS = Pattern.compile(".*/(PathParam|PathVariable);");
    private static final List<String> NAMING = Arrays.asList("value", "name");

    private PathSlots() {
    }

    /**
     * @param declared the handler's method, then each it implements or overrides (see Declarations)
     * @param desc the handler's descriptor
     * @return each slot a path's variable is bound to, with the variable's name
     */
    public static Map<Integer, String> of(final List<MethodNode> declared, final String desc) {
        final int[] slots = CallTo.argumentSlots(desc, (declared.get(0).access & Opcodes.ACC_STATIC) == 0);
        final Map<Integer, String> bound = new LinkedHashMap<>();
        IntStream.range(0, Type.getArgumentTypes(desc).length)
                .forEach(i -> binding(declared, i).ifPresent(a -> bound.put(slots[i],
                        named(a).orElseGet(() -> Parameters.name(declared, i, slots[i])))));
        bound.values().removeIf(String::isEmpty);
        return bound;
    }

    private static Optional<AnnotationNode> binding(final List<MethodNode> declared, final int i) {
        return Parameters.annotations(declared, i)
                .stream()
                .filter(a -> BINDS.matcher(a.desc).matches())
                .findFirst();
    }

    // The annotation's value or name, as its values list each name then its value
    private static Optional<String> named(final AnnotationNode a) {
        final List<Object> values = a.values == null ? Collections.emptyList() : a.values;
        return IntStream.iterate(0, at -> at + 2)
                .limit(values.size() / 2)
                .filter(at -> NAMING.contains(values.get(at)) && values.get(at + 1) instanceof String)
                .mapToObj(at -> (String) values.get(at + 1))
                .filter(name -> !name.isEmpty())
                .findFirst();
    }
}
