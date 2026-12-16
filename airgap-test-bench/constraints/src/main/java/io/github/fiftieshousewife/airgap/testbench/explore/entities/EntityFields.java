package io.github.fiftieshousewife.airgap.testbench.explore.entities;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;

// The fields an entity keeps in its table, each with its column. An entity is a class JPA keeps as rows of a table,
// marked @Entity or @Table. Its columns are its own fields', the fields' of each embeddable object it holds (marked
// @Embedded on the field or @Embeddable on the class), and those of each superclass that is mapped too: a
// @MappedSuperclass, an entity or a table's class. A field's column is the one its @Column names, else the field's own
// name, as JPA takes it. A static or transient field is kept in no column.
final class EntityFields {

    private static final List<String> MAPPED = Arrays.asList("MappedSuperclass", "Entity", "Table");
    private static final int NOT_KEPT = Opcodes.ACC_STATIC | Opcodes.ACC_TRANSIENT;
    private final ClassFiles classes;

    EntityFields(final ClassFiles classes) {
        this.classes = classes;
    }

    void each(final ClassNode entity, final BiConsumer<String, FieldNode> found) {
        addColumnsOf(entity, found, new HashSet<>());
    }

    // A class already read is passed by, so an embeddable object holding one of its own type is read once
    private void addColumnsOf(final ClassNode type, final BiConsumer<String, FieldNode> found, final Set<String> read) {
        if (!read.add(type.name)) {
            return;
        }
        keptFields(type).forEach(field -> {
            final Optional<ClassNode> embeddable = embeddable(field);
            if (embeddable.isPresent()) {
                addColumnsOf(embeddable.get(), found, read);
            } else {
                found.accept(column(field), field);
            }
        });
        mappedSuperclass(type).ifPresent(superclass -> addColumnsOf(superclass, found, read));
    }

    private static Stream<FieldNode> keptFields(final ClassNode type) {
        return type.fields.stream()
                .filter(field -> (field.access & NOT_KEPT) == 0);
    }

    private Optional<ClassNode> mappedSuperclass(final ClassNode type) {
        return Optional.ofNullable(type.superName)
                .flatMap(classes::named)
                .filter(superclass -> MAPPED.stream()
                        .anyMatch(mark -> Annotated.find(superclass.visibleAnnotations, mark).isPresent()));
    }

    private Optional<ClassNode> embeddable(final FieldNode field) {
        final boolean markedEmbedded = Annotated.find(field.visibleAnnotations, "Embedded").isPresent();
        return Types.of(field)
                .flatMap(classes::named)
                .filter(type -> markedEmbedded || Annotated.find(type.visibleAnnotations, "Embeddable").isPresent());
    }

    private static String column(final FieldNode field) {
        return Annotated.find(field.visibleAnnotations, "Column")
                .flatMap(annotation -> Annotated.value(annotation, "name"))
                .map(String::valueOf)
                .orElse(field.name);
    }
}
