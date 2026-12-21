package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

/**
 * Which type is which: each type's superclasses, read from the application's classes and, for a class they don't
 * hold, from this JVM's own class path, the JDK's classes among them. A class neither holds, such as a library's the
 * application was built with, ends the chain, so a type's superclasses above it aren't known.
 */
public final class TypeHierarchy {

    private static final String THROWABLE = "java/lang/Throwable";
    private static final Map<String, Optional<ClassNode>> READ_FROM_THIS_JVM = new ConcurrentHashMap<>();
    private final ClassIndex classes;

    public TypeHierarchy(final ClassIndex classes) {
        this.classes = classes;
    }

    /** @return the class as the application or this JVM holds it, or none; a JVM's class is read without its code */
    public Optional<ClassNode> node(final String type) {
        final ClassNode own = classes.node(type);
        return own != null ? Optional.of(own) : READ_FROM_THIS_JVM.computeIfAbsent(type, TypeHierarchy::loaded);
    }

    /** @return the type and then each of its superclasses that can be read, nearest first */
    public List<String> ancestors(final String type) {
        final Set<String> out = new LinkedHashSet<>();
        for (String t = type; t != null && out.add(t); t = superOf(t)) {
            continue;
        }
        return new ArrayList<>(out);
    }

    public boolean isA(final String type, final String other) {
        return ancestors(type).contains(other);
    }

    /**
     * @return whether the method comes from a class the application doesn't hold: no application class from the type
     *     up declares it, and one of its superclasses is a library's, read or not, as an enum's {@code name} comes
     *     from the JDK's {@code Enum} and an anonymous {@code TypeToken}'s {@code getType} from its library
     */
    public boolean declaresOutside(final String type, final String name, final String desc) {
        final List<String> chain = ancestors(type);
        return chain.stream().anyMatch(t -> classes.node(t) == null)
                && chain.stream()
                        .map(classes::node)
                        .filter(Objects::nonNull)
                        .noneMatch(n -> n.methods.stream().anyMatch(m -> m.name.equals(name) && m.desc.equals(desc)));
    }

    /** @return whether the type is a runtime exception or an error, which no method has to declare */
    public boolean isUnchecked(final String type) {
        return isA(type, "java/lang/RuntimeException") || isA(type, "java/lang/Error");
    }

    /**
     * @return whether the type can be thrown; where its chain ends at a class that can't be read, whether that class
     *     is named as an exception or an error is
     */
    public boolean isThrowable(final String type) {
        final List<String> up = ancestors(type);
        return up.contains(THROWABLE) || isUnreadThrowable(up.get(up.size() - 1));
    }

    private boolean isUnreadThrowable(final String last) {
        return !"java/lang/Object".equals(last) && !node(last).isPresent() && isThrowableName(last);
    }

    private static boolean isThrowableName(final String type) {
        return type.endsWith("Exception") || type.endsWith("Error");
    }

    private String superOf(final String type) {
        final String own = classes.superOf(type);
        return own != null ? own : node(type).map(n -> n.superName).orElse(null);
    }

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
