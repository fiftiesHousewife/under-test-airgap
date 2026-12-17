package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.Columns;
import java.util.Collections;
import java.util.Optional;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;

// The column an entity's id is kept in, as JPA names it: its Id field's Column annotation's name, else the field's own
// name; the field found in the entity's class or the nearest above it that declares one
final class EntityIds {

    private static final String ID = "persistence/Id;";
    private static final int MOST_SUPERCLASSES = 8;

    private EntityIds() {
    }

    static Optional<String> column(final ClassFiles classes, final ClassNode entity) {
        ClassNode at = entity;
        for (int steps = 0; at != null && steps <= MOST_SUPERCLASSES; steps++) {
            final Optional<String> column = declared(at);
            if (column.isPresent()) {
                return column;
            }
            at = at.superName == null ? null : classes.named(at.superName).orElse(null);
        }
        return Optional.empty();
    }

    private static Optional<String> declared(final ClassNode entity) {
        return entity.fields.stream()
                .filter(EntityIds::isId)
                .findFirst()
                .map(field -> Columns.of(entity, Collections.singleton(field.name)).getOrDefault(field.name,
                        field.name));
    }

    private static boolean isId(final FieldNode field) {
        return field.visibleAnnotations != null && field.visibleAnnotations.stream()
                .anyMatch(each -> each.desc.endsWith(ID));
    }
}
