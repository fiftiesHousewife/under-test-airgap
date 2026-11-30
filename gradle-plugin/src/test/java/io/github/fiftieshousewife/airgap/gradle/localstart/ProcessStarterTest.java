package io.github.fiftieshousewife.airgap.gradle.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

// A start is ready when its log says so, and is stopped after the waiting period; one that ends first isn't ready.
class ProcessStarterTest {

    private static StartResult start(final String script) throws java.io.IOException, InterruptedException {
        return ProcessStarter.builder().command(Arrays.asList("sh", "-c", script)).directory(new File("."))
                .environment(Collections.singletonMap("GREETING", "Started")).readyLog(Pattern.compile(
                        "Started \\S+ in [0-9.]+ seconds")).timeLimitSeconds(10).settleSeconds(1).build().start();
    }

    @Test
    void waitsForTheReadyLineThenStopsTheApplication() throws java.io.IOException, InterruptedException {
        final StartResult ready = start("echo \"$GREETING Orders in 1.5 seconds\"; sleep 30");
        final StartResult ended = start("echo failing; exit 3");

        assertAll(
                () -> assertThat(ready.isReady()).isTrue(),
                () -> assertThat(ready.getExitStatus()).as("still running when stopped").isNull(),
                () -> assertThat(ended.isReady()).isFalse(),
                () -> assertThat(ended.getExitStatus()).isEqualTo(3),
                () -> assertThat(ended.getLastOutput()).containsExactly("failing"));
    }
}
