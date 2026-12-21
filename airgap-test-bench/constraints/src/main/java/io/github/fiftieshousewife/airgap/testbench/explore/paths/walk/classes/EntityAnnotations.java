package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.EntityColumns.Column;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;

// An entity's columns as its JPA annotations map them, its superclasses' included: @Table's name and unique
// constraints, and each field's @Column or @JoinColumn with what it declares
final class EntityAnnotations {

    private static final String STRING_DESCRIPTOR = "Ljava/lang/String;";

    private EntityAnnotations() {
    }

    static EntityColumns read(final Function<String, ClassNode> nodes, final String entity) {
        final ClassNode n = nodes.apply(entity);
        if (n == null) {
            return null;
        }
        final AnnotationNode table = annotation(n.visibleAnnotations, "Table");
        final List<Column> columns = new ArrayList<>();
        for (ClassNode c = n; c != null; c = c.superName == null ? null : nodes.apply(c.superName)) {
            c.fields.stream()
                    .map(EntityAnnotations::column)
                    .filter(Objects::nonNull)
                    .forEach(columns::add);
        }
        return new EntityColumns(entity, lower(text(table, "name")), columns, together(table));
    }

    private static Column column(final FieldNode f) {
        final AnnotationNode column = annotation(f.visibleAnnotations, "Column");
        final AnnotationNode join = annotation(f.visibleAnnotations, "JoinColumn");
        final AnnotationNode mapped = column != null ? column : join;
        if (mapped == null) {
            return null;
        }
        return Column.builder()
                .field(f.name)
                .column(nameOf(mapped, f))
                .nullable(isNot(mapped, "nullable") && isNot(annotation(f.visibleAnnotations, "ManyToOne"), "optional"))
                .unique(Boolean.TRUE.equals(value(mapped, "unique")))
                .length(lengthOf(column, f))
                .references(join == null ? null : Type.getType(f.desc).getInternalName())
                .build();
    }

    // The column's name as declared, else the field's
    private static String nameOf(final AnnotationNode mapped, final FieldNode f) {
        final String name = text(mapped, "name");
        return lower(name == null ? f.name : name);
    }

    private static List<List<String>> together(final AnnotationNode table) {
        final Object constraints = value(table, "uniqueConstraints");
        return constraints instanceof List ? ((List<?>) constraints).stream()
                .map(u -> value((AnnotationNode) u, "columnNames"))
                .filter(List.class::isInstance)
                .map(names -> ((List<?>) names).stream()
                        .map(x -> lower(String.valueOf(x)))
                        .collect(Collectors.toList()))
                .collect(Collectors.toList()) : Collections.emptyList();
    }

    // The length a text column declares, or 0 for none
    private static int lengthOf(final AnnotationNode column, final FieldNode f) {
        final Object length = value(column, "length");
        return STRING_DESCRIPTOR.equals(f.desc) && length instanceof Integer ? (Integer) length : 0;
    }

    private static boolean isNot(final AnnotationNode a, final String key) {
        return !Boolean.FALSE.equals(value(a, key));
    }

    // The annotation of jakarta.persistence or javax.persistence by its simple name
    private static AnnotationNode annotation(final List<AnnotationNode> as, final String simple) {
        return as == null ? null : as.stream()
                .filter(a -> a.desc.endsWith("/persistence/" + simple + ";"))
                .findFirst()
                .orElse(null);
    }

    private static String text(final AnnotationNode a, final String key) {
        final Object v = value(a, key);
        return v == null ? null : String.valueOf(v);
    }

    private static Object value(final AnnotationNode a, final String key) {
        if (a == null || a.values == null) {
            return null;
        }
        for (int i = 0; i < a.values.size(); i += 2) {
            if (a.values.get(i).equals(key)) {
                return a.values.get(i + 1);
            }
        }
        return null;
    }

    private static String lower(final String name) {
        return name == null ? null : name.toLowerCase(Locale.ROOT);
    }
}
