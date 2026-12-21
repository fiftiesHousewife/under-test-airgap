package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class ConstTest {

    @Test
    @DisplayName("A constant holds a value hashed by its content, and refuses one whose hash may differ in another JVM")
    void holdsOnlyValuesHashedByContent() {
        assertAll(
                () -> assertThat(new Const("text").getValue()).isEqualTo("text"),
                () -> assertThat(new Const(2.5d).hashCode()).isEqualTo(new Const(2.5d).hashCode()),
                () -> assertThat(new Const(Type.getType(String.class)).getValue()).isNotNull(),
                () -> assertThat(new Const(null).getValue()).isNull(),
                () -> assertThatThrownBy(() -> new Const(TimeUnit.SECONDS))
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("may hash differently in another JVM"));
    }
}
