package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.ClassIndex;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.objectweb.asm.ClassReader;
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
    private static final Map<String, Optional<ClassNode>> READ_CLASSES = new ConcurrentHashMap<>();
    private static final int DEEPEST = 12;
    private final ClassIndex classes;
    private final Throwables throwables;

    public Declared(final ClassIndex classes, final Throwables throwables) {
        this.classes = classes;
        this.throwables = throwables;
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
        return type == null || BROAD.contains(type) || isUnchecked(type);
    }

    // Unchecked by its superclasses, the JDK's read from this JVM's own classes when the application's don't hold them
    private boolean isUnchecked(final String type) {
        return throwables.isRuntime(type) || isA(type, "java/lang/RuntimeException") || isA(type, "java/lang/Error");
    }

    private boolean related(final String thrown, final String caught) {
        return BROAD.contains(thrown) || isA(thrown, caught) || isA(caught, thrown);
    }

    private boolean isA(final String type, final String other) {
        int depth = 0;
        for (String t = type; t != null && depth < DEEPEST; t = superOf(t), depth++) {
            if (t.equals(other)) {
                return true;
            }
        }
        return false;
    }

    private String superOf(final String type) {
        final String known = classes.supers().get(type);
        return known != null ? known : node(type).map(n -> n.superName).orElse(null);
    }

    // The exceptions the method states, looked for in its class and then each superclass
    private Optional<Collection<String>> declared(final MethodInsnNode call) {
        int depth = 0;
        for (String t = call.owner; t != null && depth < DEEPEST; t = superOf(t), depth++) {
            final Optional<ClassNode> n = node(t);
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

    private Optional<ClassNode> node(final String type) {
        final ClassNode own = classes.node(type);
        return own != null ? Optional.of(own) : READ_CLASSES.computeIfAbsent(type, Declared::loaded);
    }

    // The class as this JVM's own class path holds it, the JDK's classes among them
    private static Optional<ClassNode> loaded(final String type) {
        try (InputStream in = ClassLoader.getSystemResourceAsStream(type + ".class")) {
            if (in == null) {
                return Optional.empty();
            }
            final ClassNode n = new ClassNode();
            new ClassReader(in).accept(n, ClassReader.SKIP_CODE);
            return Optional.of(n);
        } catch (IOException unreadable) {
            return Optional.empty();
        }
    }
}
