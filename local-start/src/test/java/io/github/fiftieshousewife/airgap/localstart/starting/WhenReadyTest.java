package io.github.fiftieshousewife.airgap.localstart.starting;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// What the loop does with a ready start, from what a person asked for: running only the creates keeps the application
// running afterwards, whether or not keeping it running was asked for too
class WhenReadyTest {

    @Test
    void runsTheCreatesThenKeepsTheApplicationRunningWhenOnlyTheCreatesAreAskedFor() {
        assertThat(WhenReady.of(false, true)).isEqualTo(WhenReady.CREATES_THEN_KEPT_RUNNING);
    }

    @Test
    void exercisesTheStartWhenNothingIsAskedFor() {
        assertThat(WhenReady.of(false, false)).isEqualTo(WhenReady.EXERCISED);
    }
}
