package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;

class ColumnsTest {

    private static AnnotationNode annotation(final String type, final String name) {
        final AnnotationNode annotation = new AnnotationNode(type);
        if (name != null) {
            annotation.visit("nullable", Boolean.FALSE);
            annotation.visit("name", name);
        }
        return annotation;
    }

    private static FieldNode field(final String name, final AnnotationNode annotation) {
        final FieldNode field = new FieldNode(Opcodes.ACC_PRIVATE, name, "Ljava/lang/Integer;", null, null);
        if (annotation != null) {
            field.visibleAnnotations = new ArrayList<>(Arrays.asList(annotation));
        }
        return field;
    }

    private static ClassNode entity(final FieldNode... fields) {
        final ClassNode entity = new ClassNode();
        entity.name = "a/b/Client";
        entity.fields.addAll(Arrays.asList(fields));
        return entity;
    }

    private static Set<String> read(final String... fields) {
        return new HashSet<>(Arrays.asList(fields));
    }

    @Test
    void readsTheColumnEachJakartaOrJavaxAnnotationNamesForEachFieldRead() {
        assertThat(Columns.of(entity(field("status", annotation("Ljakarta/persistence/Column;", "status_enum")),
                field("level", annotation("Ljavax/persistence/Column;", "level_enum"))), read("status", "level")))
                .containsOnly(entry("status", "status_enum"), entry("level", "level_enum"));
    }

    @Test
    void leavesOutAFieldNotRead() {
        assertThat(Columns.of(entity(field("status", annotation("Ljakarta/persistence/Column;", "status_enum"))),
                read("level"))).isEmpty();
    }

    @Test
    void leavesOutAFieldWhoseAnnotationNamesNoColumnOrThatHasNone() {
        assertThat(Columns.of(entity(field("status", annotation("Ljakarta/persistence/Column;", null)),
                field("level", null), field("kind", annotation("Ljakarta/persistence/Id;", "kind"))),
                read("status", "level", "kind"))).isEmpty();
    }

    @Test
    void readsTheTableTheEntitysAnnotationNames() {
        final ClassNode entity = entity();
        entity.visibleAnnotations = new ArrayList<>(Arrays.asList(
                annotation("Ljakarta/persistence/Entity;", null), annotation("Ljavax/persistence/Table;", "m_client")));

        assertThat(Columns.table(entity)).isEqualTo("m_client");
    }

    @Test
    void readsNoTableWhenTheEntityNamesNone() {
        assertThat(Columns.table(entity())).isNull();
    }
}
