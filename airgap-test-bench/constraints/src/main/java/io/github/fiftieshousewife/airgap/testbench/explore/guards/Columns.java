package io.github.fiftieshousewife.airgap.testbench.explore.guards;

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

/**
 * The table an entity is kept in, and the column each of its fields is kept in, as its JPA Table and Column
 * annotations name them, javax's or jakarta's. A name not given is left out, rather than guessed from the class's or
 * field's name.
 */
public final class Columns {

    private static final Set<String> COLUMNS = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList("Ljakarta/persistence/Column;", "Ljavax/persistence/Column;")));
    private static final Set<String> TABLES = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList("Ljakarta/persistence/Table;", "Ljavax/persistence/Table;")));

    private Columns() {
    }

    /**
     * @param entity an entity's class
     * @return the table its JPA Table annotation names; null if none names one
     */
    public static String table(final ClassNode entity) {
        return entity.visibleAnnotations == null ? null : entity.visibleAnnotations.stream()
                .filter(each -> TABLES.contains(each.desc)).findFirst().flatMap(Columns::name).orElse(null);
    }

    /**
     * @param entity an entity's class
     * @param fields names of fields it declares
     * @return the column each of them is kept in, of those whose JPA Column annotation names one
     */
    public static Map<String, String> of(final ClassNode entity, final Set<String> fields) {
        final Map<String, String> columns = new LinkedHashMap<>();
        for (final FieldNode field : entity.fields) {
            if (fields.contains(field.name) && field.visibleAnnotations != null) {
                field.visibleAnnotations.stream().filter(each -> COLUMNS.contains(each.desc)).findFirst()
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
