package io.github.fiftieshousewife.airgap.localstart.classfile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A class file read without loading the class: its name, superclass, whether it is an enum, its fields, and the
// values of the annotations on it that are text, numbers or an enum's constant
class ClassFileTest {

    private static ClassFile shade() throws IOException {
        try (InputStream in = Shade.class.getResourceAsStream("Shade.class")) {
            return ClassFile.of(in.readAllBytes());
        }
    }

    @Test
    void readsTheNamesAndTheFields() throws IOException {
        final ClassFile file = shade();
        assertAll(
                () -> assertThat(file.getName()).endsWith("/localstart/classfile/Shade"),
                () -> assertThat(file.getSuperName()).isEqualTo("java/lang/Enum"),
                () -> assertThat(file.isEnum()).isTrue(),
                () -> assertThat(file.getFields().stream().filter(JavaField::isEnumConstant).map(JavaField::getName)
                        .collect(Collectors.toList())).containsExactly("LIGHT", "DARK"));
    }

    @Test
    void readsAnnotationValuesThatAreTextNumbersOrConstants() throws IOException {
        final Map<String, Object> labelled = shade().getAnnotations()
                .get("Lio/github/fiftieshousewife/airgap/localstart/classfile/Labelled;");
        assertThat(labelled).containsOnlyKeys("name", "size", "kind").containsEntry("name", "shade")
                .containsEntry("kind", "TYPE");
    }

    @Test
    void rejectsBytesThatArentAClassFile() {
        assertThatThrownBy(() -> ClassFile.of(new byte[] {1, 2, 3, 4})).isInstanceOf(IOException.class);
    }
}
