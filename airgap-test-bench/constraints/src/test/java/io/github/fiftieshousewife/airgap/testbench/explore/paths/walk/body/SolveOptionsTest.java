package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SolveOptionsTest {

    private static final String REQUEST =
            "{\"__airgapSolve\": {\"rows\": \"made\", \"given\": {\"clientId\": 2, \"productId\": 14}}}";

    @Test
    @DisplayName("A request's settings are read as text, and its given values replace the start body's")
    void readsTheSettingsAndTheGivenValues() {
        final Map<String, Object> start = new LinkedHashMap<>();
        start.put("clientId", 1);
        start.put("principal", 100);
        assertAll(
                () -> assertThat(SolveOptions.of(REQUEST).option("rows")).isEqualTo("made"),
                () -> assertThat(SolveOptions.of(REQUEST).option("seconds")).isNull(),
                () -> assertThat(SolveOptions.of(REQUEST).withGiven(start))
                        .containsEntry("clientId", 2L)
                        .containsEntry("productId", 14L)
                        .containsEntry("principal", 100),
                () -> assertThat(SolveOptions.of(null).withGiven(start)).isSameAs(start),
                () -> assertThat(SolveOptions.of("loans").option("rows")).isNull());
    }

    @Test
    @DisplayName("A field given as null is left out of the start body")
    void leavesOutAFieldGivenAsNull() {
        final Map<String, Object> start = new LinkedHashMap<>();
        start.put("closeDate", "10 July 2022");
        start.put("principal", 100);
        assertThat(SolveOptions.of("{\"__airgapSolve\": {\"given\": {\"closeDate\": null}}}").withGiven(start))
                .containsOnlyKeys("principal");
    }
}
