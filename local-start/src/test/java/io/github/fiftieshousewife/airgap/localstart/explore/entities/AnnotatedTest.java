package io.github.fiftieshousewife.airgap.localstart.explore.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.AnnotationNode;

class AnnotatedTest {

    private static AnnotationNode annotation(final String desc, final Object... values) {
        final AnnotationNode node = new AnnotationNode(desc);
        node.values = values.length == 0 ? null : Arrays.asList(values);
        return node;
    }

    @Test
    void findsJavaxsAndJakartasAnnotationByItsSimpleNameOnly() {
        final AnnotationNode javax = annotation("Ljavax/persistence/Column;");
        final AnnotationNode jakarta = annotation("Ljakarta/persistence/Table;");
        final AnnotationNode other = annotation("Lorg/other/Column;");

        assertAll(
                () -> assertThat(Annotated.find(Arrays.asList(other, javax), "Column")).contains(javax),
                () -> assertThat(Annotated.find(Collections.singletonList(jakarta), "Table")).contains(jakarta),
                () -> assertThat(Annotated.find(Collections.singletonList(other), "Column")).isEmpty(),
                () -> assertThat(Annotated.find(Collections.singletonList(jakarta), "Tab")).isEmpty(),
                () -> assertThat(Annotated.find(null, "Column")).isEmpty());
    }

    @Test
    void readsAValueAnEnumsConstantNameAndNothingForAnElementNotGiven() {
        final AnnotationNode column = annotation("Ljakarta/persistence/Column;", "length", 20, "name", "status");
        final AnnotationNode enumerated = annotation("Ljakarta/persistence/Enumerated;", "value",
                new String[] {"Ljakarta/persistence/EnumType;", "STRING"});

        assertAll(
                () -> assertThat(Annotated.value(column, "name")).contains("status"),
                () -> assertThat(Annotated.value(column, "length")).contains(20),
                () -> assertThat(Annotated.value(enumerated, "value")).contains("STRING"),
                () -> assertThat(Annotated.value(column, "nullable")).isEmpty(),
                () -> assertThat(Annotated.value(annotation("Ljakarta/persistence/Id;"), "name")).isEmpty());
    }
}
