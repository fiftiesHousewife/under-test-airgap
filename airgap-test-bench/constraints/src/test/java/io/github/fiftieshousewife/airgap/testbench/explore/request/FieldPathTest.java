package io.github.fiftieshousewife.airgap.testbench.explore.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FieldPathTest {

    @Test
    @DisplayName("Two paths of one text are equal, and a path is shown as its text")
    void isEqualByItsTextAndShownAsIt() {
        assertAll(
                () -> assertThat(FieldPath.of("charges[0].chargeId")).isEqualTo(FieldPath.of("charges[0].chargeId")),
                () -> assertThat(FieldPath.of("a.b")).hasToString("a.b"));
    }
}
