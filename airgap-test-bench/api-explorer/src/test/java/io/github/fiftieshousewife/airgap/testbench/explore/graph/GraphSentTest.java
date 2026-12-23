package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GraphSentTest {

    private static final GraphSent REJECTED = sent(400, "a.B.check:10", 50);

    @Test
    @DisplayName("A request is further on at a later line, not at the same frame after more comparisons, nor as a 5xx")
    void isFurtherAtAnotherFrameOrAfterMoreComparisons() {
        assertAll(
                () -> assertThat(sent(400, "a.B.check:20", 10).isFurtherThan(REJECTED)).isTrue(),
                () -> assertThat(sent(400, "a.B.check:10", 60).isFurtherThan(REJECTED)).isFalse(),
                () -> assertThat(sent(400, "a.B.check:10", 40).isFurtherThan(REJECTED)).isFalse(),
                () -> assertThat(sent(400, "a.B.check:5", 90).isFurtherThan(REJECTED)).isFalse(),
                () -> assertThat(sent(500, "c.D.parse:5", 90).isFurtherThan(REJECTED)).isFalse(),
                () -> assertThat(new GraphSent("r", 201, "{}", null, 0).isFurtherThan(REJECTED)).isTrue());
    }

    @Test
    @DisplayName("A request throwing at the same frame is further on where its response lists fewer problems")
    void isFurtherWhereItsResponseListsFewerProblems() {
        final Fault at = new Fault("", "Refused", "a.B.check:10");
        assertThat(new GraphSent("r", 400, "{\"errors\":[1]}", at, 10)
                .isFurtherThan(new GraphSent("r", 400, "{\"errors\":[1,2]}", at, 50))).isTrue();
    }

    private static GraphSent sent(final int status, final String at, final int compared) {
        return new GraphSent("r", status, "", new Fault("", "Refused", at), compared);
    }
}
