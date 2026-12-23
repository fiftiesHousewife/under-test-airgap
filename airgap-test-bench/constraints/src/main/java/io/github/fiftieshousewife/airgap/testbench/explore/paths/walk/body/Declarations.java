package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * A handler's method and each method of the same name and descriptor in the classes and interfaces above its class,
 * the handler first: a framework reads a parameter's annotations from any of them, as a controller that implements an
 * interface generated from an API document keeps them only on the interface's methods.
 */
public final class Declarations {

    private Declarations() {
    }

    /**
     * @param nodes each class read by its internal name, null for one not read
     * @param owner the internal name of the handler's class
     * @param handler the handler's method in it
     * @return the handler, then each method it implements or overrides
     */
    public static List<MethodNode> of(final Function<String, ClassNode> nodes, final String owner,
            final MethodNode handler) {
        final List<MethodNode> declared = new ArrayList<>(Collections.singletonList(handler));
        above(nodes, owner, new LinkedHashSet<>()).stream()
                .map(nodes)
                .filter(Objects::nonNull)
                .flatMap(type -> type.methods.stream())
                .filter(m -> m.name.equals(handler.name) && m.desc.equals(handler.desc))
                .forEach(declared::add);
        return declared;
    }

    // The classes and interfaces above the type that are read, nearest first
    private static Set<String> above(final Function<String, ClassNode> nodes, final String type,
            final Set<String> seen) {
        final ClassNode node = nodes.apply(type);
        if (node == null) {
            return seen;
        }
        final List<String> parents = new ArrayList<>(node.interfaces);
        if (node.superName != null) {
            parents.add(0, node.superName);
        }
        parents.stream()
                .filter(seen::add)
                .collect(Collectors.toList())
                .forEach(parent -> above(nodes, parent, seen));
        return seen;
    }
}
