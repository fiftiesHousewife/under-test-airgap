package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.TypeHierarchy;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Whether a call may throw a checked exception a catch block catches: only if the method it calls declares it, as
 * the application's class or a class this JVM can load states; a method whose class can't be read may throw anything.
 */
public final class Declared {

    private static final Set<String> BROAD = new HashSet<>(Arrays.asList("java/lang/Throwable", "java/lang/Exception",
            "java/lang/RuntimeException", "java/lang/Error"));
    private final TypeHierarchy types;

    public Declared(final TypeHierarchy types) {
        this.types = types;
    }

    /**
     * @param caught the types the catch blocks catch, null for any
     * @return whether the call may throw one of them
     */
    public boolean mayThrow(final MethodInsnNode call, final Collection<String> caught) {
        if (caught.stream().anyMatch(this::catchesUnchecked)) {
            return true;
        }
        return declared(call)
                .map(thrown -> thrown.stream().anyMatch(t -> caught.stream().anyMatch(c -> related(t, c))))
                .orElse(true);
    }

    private boolean catchesUnchecked(final String type) {
        return type == null || BROAD.contains(type) || types.isUnchecked(type);
    }

    private boolean related(final String thrown, final String caught) {
        return BROAD.contains(thrown) || types.isA(thrown, caught) || types.isA(caught, thrown);
    }

    // The exceptions the method states, looked for in its class and then each superclass
    private Optional<Collection<String>> declared(final MethodInsnNode call) {
        for (final String t : types.ancestors(call.owner)) {
            final Optional<ClassNode> n = types.node(t);
            if (!n.isPresent()) {
                return Optional.empty();
            }
            final Optional<MethodNode> m = methodIn(n.get(), call);
            if (m.isPresent()) {
                return Optional.of(m.get().exceptions);
            }
        }
        return Optional.empty();
    }

    private static Optional<MethodNode> methodIn(final ClassNode n, final MethodInsnNode call) {
        return n.methods.stream()
                .filter(x -> x.name.equals(call.name) && x.desc.equals(call.desc))
                .findFirst();
    }
}
