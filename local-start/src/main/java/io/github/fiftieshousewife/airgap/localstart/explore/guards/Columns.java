package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;

// The column each of an entity's fields is kept in, as its JPA Column annotation names it, javax's or jakarta's. A
// field with no name given is left out, rather than its column guessed from its name.
final class Columns {

    private static final Set<String> COLUMN = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList("Ljakarta/persistence/Column;", "Ljavax/persistence/Column;")));

    private Columns() {
    }

    static Map<String, String> of(final ClassNode entity, final Set<String> fields) {
        final Map<String, String> columns = new LinkedHashMap<>();
        for (final FieldNode field : entity.fields) {
            if (fields.contains(field.name) && field.visibleAnnotations != null) {
                field.visibleAnnotations.stream().filter(each -> COLUMN.contains(each.desc)).findFirst()
                        .flatMap(Columns::name).ifPresent(name -> columns.put(field.name, name));
            }
        }
        return columns;
    }

    private static Optional<String> name(final AnnotationNode column) {
        final List<Object> values = column.values;
        for (int at = 0; values != null && at + 1 < values.size(); at += 2) {
            if ("name".equals(values.get(at))) {
                return Optional.of(String.valueOf(values.get(at + 1)));
            }
        }
        return Optional.empty();
    }
}
