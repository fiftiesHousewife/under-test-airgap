package io.github.fiftieshousewife.airgap.localstart.types;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// A Java type's format, plain value and JSON type come from the types table
class JavaTypesTest {

    @Test
    void readsATypesFormatUnlessADatedTypeHasAPatternOfItsOwn() {
        assertAll(
                () -> assertThat(JavaTypes.formatOf("java.util.UUID", false)).hasValue("uuid"),
                () -> assertThat(JavaTypes.formatOf("java.time.LocalDate", false)).hasValue("date"),
                () -> assertThat(JavaTypes.formatOf("java.time.LocalDate", true)).isEmpty(),
                () -> assertThat(JavaTypes.formatOf("org.example.Unknown", false)).isEmpty());
    }

    @Test
    void readsAPlainValueByFormatAndByJavaType() {
        assertAll(
                () -> assertThat(JavaTypes.plainOf("uuid")).hasValue("00000000-0000-4000-8000-000000000001"),
                () -> assertThat(JavaTypes.plainOfJava("java.lang.Long")).hasValue("1"),
                () -> assertThat(JavaTypes.jsonOf("java.util.List")).hasValue("array"),
                () -> assertThat(JavaTypes.jsonOf("java.util.UUID")).isEmpty());
    }

    @Test
    void tellsAFormatsKind() {
        assertAll(
                () -> assertThat(JavaTypes.isFormat("uuid")).isTrue(),
                () -> assertThat(JavaTypes.isMarked("uuid")).isTrue(),
                () -> assertThat(JavaTypes.isDated("date")).isTrue(),
                () -> assertThat(JavaTypes.isText("uuid")).isTrue(),
                () -> assertThat(JavaTypes.isText("date")).isFalse());
    }
}
