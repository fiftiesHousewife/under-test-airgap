package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReflectedTest {

    @Test
    @DisplayName("A number from the body is passed as its text to a method that takes any text")
    void passesANumberAsText() {
        assertAll(
                () -> assertThat(Reflected.converted(12, CharSequence.class)).isEqualTo("12"),
                () -> assertThat(Reflected.converted(12, String.class)).isEqualTo("12"),
                () -> assertThat(Reflected.converted(new StringBuilder("x"), CharSequence.class))
                        .isInstanceOf(StringBuilder.class));
    }
}
