package io.github.fiftieshousewife.airgap.testbench.explore.creates.values;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

class PlainValuesTest {

    @Test
    void givesALackedFieldOfAFormatTheTypesTablesPlainValueAndAnyOtherNumberOne() {
        assertAll(
                () -> assertThat(PlainValues.ofType("currency")).isEqualTo("USD"),
                () -> assertThat(PlainValues.ofType("boolean")).isEqualTo("true"),
                () -> assertThat(PlainValues.ofType("integer")).isEqualTo("1"));
    }
}
