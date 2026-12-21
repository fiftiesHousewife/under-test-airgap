package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BricsSyntaxTest {

    @Test
    @DisplayName("A class written with a backslash becomes its members, a group that captures nothing a group, and a"
            + " quote escaped")
    void writesJavasFormsInBricsSyntax() {
        assertAll(
                () -> assertThat(BricsSyntax.of("\\d{2}[\\w-]")).contains("[0-9]{2}[a-zA-Z0-9_-]"),
                () -> assertThat(BricsSyntax.of("(?:ab)+\\.")).contains("(ab)+\\."),
                () -> assertThat(BricsSyntax.of("\"a\"")).contains("\\\"a\\\""));
    }

    @Test
    @DisplayName("A form brics has no way to write gives none")
    void givesNoneForAFormBricsCantWrite() {
        assertAll(
                () -> assertThat(BricsSyntax.of("\\bword")).isEmpty(),
                () -> assertThat(BricsSyntax.of("(?=.*\\d).+")).isEmpty(),
                () -> assertThat(BricsSyntax.of("(a)\\1")).isEmpty(),
                () -> assertThat(BricsSyntax.of("ab\\")).isEmpty());
    }
}
