package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.tables.Column;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ColumnBoundsTest {

    private static Map<String, String> limits(final String type, final int size, final int scale) {
        return ColumnBounds.of(Column.builder().name("rate").type(type).size(size).scale(scale).build()).getLimits();
    }

    @Test
    @DisplayName("A number column holds its type's range: a whole number's, or a decimal's from its digits")
    void boundsANumberColumnByItsType() {
        assertAll(
                () -> assertThat(limits("SMALLINT", 5, 0)).containsEntry("maximum", "32767")
                        .containsEntry("minimum", "-32768"),
                () -> assertThat(limits("DECIMAL", 19, 6)).containsEntry("maximum", "9999999999999.999999"),
                () -> assertThat(limits("numeric", 5, 2)).containsEntry("minimum", "-999.99"),
                () -> assertThat(limits("DOUBLE PRECISION", 53, 0)).isEmpty());
    }
}
