package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The application's classes: their names, superclasses, subtypes and annotations' text, each read when first asked.
 * Every list it gives is in the order of the classes' names, whatever order they were found in, so what path reading
 * writes is the same from run to run and machine to machine.
 */
public final class ClassIndex {

    private final Function<String, Optional<byte[]>> bytes;
    private final Set<String> known = new LinkedHashSet<>();
    private final Map<String, ClassNode> nodes = new HashMap<>();
    private final Map<String, List<String>> subtypes = new HashMap<>();
    private final Map<String, String> superclasses = new HashMap<>();
    private final Map<String, Set<String>> annotationValues = new HashMap<>();

    /** Indexes the application's classes, by their internal names, reading each file's bytes by its path. */
    public ClassIndex(final Function<String, Optional<byte[]>> bytes, final Collection<String> classes) {
        this.bytes = bytes;
        new TreeSet<>(classes).forEach(this::index);
    }

    public Set<String> names() {
        return Collections.unmodifiableSet(known);
    }

    /** @return the class's superclass, or null for a class that isn't the application's */
    public String superOf(final String type) {
        return superclasses.get(type);
    }

    public List<String> subtypesOf(final String type) {
        return subtypes.getOrDefault(type, Collections.emptyList());
    }

    /** @return the text of each annotation's values on the class, or none */
    public Set<String> annotationValuesOf(final String type) {
        return annotationValues.get(type);
    }

    /** @return the class as read, or null if it isn't among the application's classes */
    public ClassNode node(final String owner) {
        if (nodes.containsKey(owner) || !known.contains(owner)) {
            return nodes.get(owner);
        }
        final Optional<byte[]> read = bytes.apply(owner + ".class");
        if (!read.isPresent()) {
            return null;
        }
        final ClassNode found = new ClassNode();
        new ClassReader(read.get()).accept(found, 0);
        nodes.put(owner, found);
        return found;
    }

    /** @return whether path reading can't see into the method: it has no code, or code a persistence library added */
    public static boolean isOpaque(final MethodNode m) {
        return m == null || m.instructions.size() == 0 || m.name.startsWith("_persistence_")
                || m.name.startsWith("$$_hibernate");
    }

    /** @return the method the class declares, or null if it declares none by that name and descriptor */
    public MethodNode method(final String owner, final String name, final String desc) {
        final ClassNode n = node(owner);
        if (n == null) {
            return null;
        }
        return n.methods.stream()
                .filter(m -> m.name.equals(name) && m.desc.equals(desc))
                .findFirst()
                .orElse(null);
    }

    /** @return the constant value of a field the class declares, or null */
    public Object constantValue(final String owner, final String field) {
        final ClassNode n = node(owner);
        final FieldNode f = n == null ? null : fieldOf(n, field);
        return f == null ? null : f.value;
    }

    private static FieldNode fieldOf(final ClassNode n, final String field) {
        return n.fields.stream()
                .filter(f -> f.name.equals(field))
                .findFirst()
                .orElse(null);
    }

    private void index(final String name) {
        bytes.apply(name + ".class").map(ClassReader::new).ifPresent(this::index);
    }

    private void index(final ClassReader r) {
        final String name = r.getClassName();
        known.add(name);
        if (r.getSuperName() != null) {
            superclasses.put(name, r.getSuperName());
            subtypes.computeIfAbsent(r.getSuperName(), ignoredK -> new ArrayList<>()).add(name);
        }
        for (final String i : r.getInterfaces()) {
            subtypes.computeIfAbsent(i, ignoredK -> new ArrayList<>()).add(name);
        }
        final Set<String> values = new TreeSet<>();
        r.accept(annotationTexts(values), ClassReader.SKIP_CODE);
        if (!values.isEmpty()) {
            annotationValues.put(name, values);
        }
    }

    private static ClassVisitor annotationTexts(final Set<String> values) {
        return new ClassVisitor(Opcodes.ASM9) {
            @Override
            public AnnotationVisitor visitAnnotation(final String descriptor, final boolean visible) {
                return new AnnotationVisitor(Opcodes.ASM9) {
                    @Override
                    public void visit(final String name, final Object value) {
                        if (value instanceof String) {
                            values.add((String) value);
                        }
                    }
                };
            }
        };
    }
}
