package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GraphSentTest {

    private static final GraphSent REJECTED = sent(400, "a.B.check:10", 50);

    @Test
    @DisplayName("Further on: a later line, not the same frame after more comparisons, nor a 5xx not thrown later")
    void isFurtherAtAnotherFrameOrAfterMoreComparisons() {
        assertAll(
                () -> assertThat(sent(400, "a.B.check:20", 10).isFurtherThan(REJECTED)).isTrue(),
                () -> assertThat(sent(400, "a.B.check:10", 60).isFurtherThan(REJECTED)).isFalse(),
                () -> assertThat(sent(400, "a.B.check:10", 40).isFurtherThan(REJECTED)).isFalse(),
                () -> assertThat(sent(400, "a.B.check:5", 90).isFurtherThan(REJECTED)).isFalse(),
                () -> assertThat(sent(500, "c.D.parse:5", 90).isFurtherThan(REJECTED)).isFalse(),
                () -> assertThat(new GraphSent("r", 500, "", new Fault("", "Refused", "x.Y.read:1")
                        .withFrames(Arrays.asList("x.Y.read:1", "a.B.check:30")), 0)
                        .isFurtherThan(new GraphSent("r", 400, "", new Fault("", "Refused", "a.B.check:10")
                                .withFrames(Collections.singletonList("a.B.check:10")), 0))).isTrue(),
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
