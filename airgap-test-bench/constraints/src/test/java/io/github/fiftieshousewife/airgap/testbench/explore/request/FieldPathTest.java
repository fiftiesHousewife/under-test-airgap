package io.github.fiftieshousewife.airgap.testbench.explore.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FieldPathTest {

    @Test
    @DisplayName("A path's last part is its last name with its indexes left off, and two paths of one text are equal")
    void givesItsLastPartAndIsEqualByItsText() {
        assertAll(
                () -> assertThat(FieldPath.of("charges[0].chargeId").lastPart()).isEqualTo("chargeId"),
                () -> assertThat(FieldPath.of("order.tags[1]").lastPart()).isEqualTo("tags"),
                () -> assertThat(FieldPath.of("a.b")).isEqualTo(FieldPath.of("a.b")),
                () -> assertThat(FieldPath.of("a.b")).isLessThan(FieldPath.of("a.c")));
    }
}
