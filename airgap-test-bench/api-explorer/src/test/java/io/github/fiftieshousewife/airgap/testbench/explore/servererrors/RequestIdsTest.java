package io.github.fiftieshousewife.airgap.testbench.explore.servererrors;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RequestIdsTest {

    @Test
    @DisplayName("Without a run's prefix, a request's id is its number")
    void countsFromOne() {
        final RequestIds ids = new RequestIds("");
        ids.next();
        assertThat(ids.next()).isEqualTo("2");
    }

    @Test
    @DisplayName("Two runs with prefixes of their own send ids that differ, each counted from 1")
    void keepsEachRunsIdsApart() {
        assertThat(Arrays.asList(new RequestIds("run1").next(), new RequestIds("run2").next()))
                .containsExactly("run1-1", "run2-1");
    }

    @Test
    @DisplayName("A request that carries an id of its run's is read by that id, and the count goes on after it")
    void takesTheIdARequestCarries() {
        final RequestIds ids = new RequestIds("");
        ids.sentWith("run3-7");
        assertThat(Arrays.asList(ids.last(), ids.sentWith(null))).containsExactly("run3-7", "1");
    }
}
