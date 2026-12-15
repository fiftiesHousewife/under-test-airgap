package io.github.fiftieshousewife.airgap.localstart.explore.entities;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;

// Each field an entity keeps in its table, by its column: its own, those of the superclasses it extends that are
// mapped, entities or tables, and those of the embeddable objects it holds. A field's column is the one its Column
// annotation names, or else the field's own name, as JPA takes it.
final class EntityFields {

    private static final List<String> MAPPED = Arrays.asList("MappedSuperclass", "Entity", "Table");
    private final ClassFiles classes;

    EntityFields(final ClassFiles classes) {
        this.classes = classes;
    }

    void each(final ClassNode entity, final BiConsumer<String, FieldNode> found) {
        walk(entity, found, new HashSet<>());
    }

    private void walk(final ClassNode type, final BiConsumer<String, FieldNode> found, final Set<String> seen) {
        if (!seen.add(type.name)) {
            return;
        }
        type.fields.stream().filter(field -> (field.access & (Opcodes.ACC_STATIC | Opcodes.ACC_TRANSIENT)) == 0)
                .forEach(field -> {
                    final Optional<ClassNode> embedded = embedded(field);
                    if (embedded.isPresent()) {
                        walk(embedded.get(), found, seen);
                    } else {
                        found.accept(column(field), field);
                    }
                });
        Optional.ofNullable(type.superName).flatMap(classes::named).filter(EntityFields::isMapped)
                .ifPresent(parent -> walk(parent, found, seen));
    }

    private static boolean isMapped(final ClassNode type) {
        return MAPPED.stream().anyMatch(each -> Annotated.find(type.visibleAnnotations, each).isPresent());
    }

    // The class of a field that holds an embeddable object, marked so on the field or on the class
    private Optional<ClassNode> embedded(final FieldNode field) {
        final Optional<ClassNode> type = Types.of(field).flatMap(classes::named);
        return type.filter(each -> Annotated.find(field.visibleAnnotations, "Embedded").isPresent()
                || Annotated.find(each.visibleAnnotations, "Embeddable").isPresent());
    }

    private static String column(final FieldNode field) {
        return Annotated.find(field.visibleAnnotations, "Column").flatMap(each -> Annotated.value(each, "name"))
                .map(String::valueOf).orElse(field.name);
    }
}
