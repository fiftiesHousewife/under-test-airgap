package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.starting.StartResult;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A call to a system the settings keep refused, such as a library's update check, neither stops the loop nor gets a
// stand-in: the loop goes on past it, and names it when it ends.
class KeptRefusedTest {

    private static final String UPDATE_CHECK = "{\"kind\": \"tcp\", \"target\": \"www.terracotta.org:80\","
            + " \"outcome\": \"refused\", \"caller\": \"(unknown)\"}";
    private static final String SETTINGS = "{\"systems\": [{\"id\": \"update-check\", \"addresses\":"
            + " [\"www.terracotta.org\"], \"approach\": \"keep-refused\"}]}";

    @Test
    void goesOnPastACallKeptRefusedAndNamesIt(@TempDir final Path folder) throws IOException, InterruptedException {
        final List<List<String>> reports = Collections.singletonList(Collections.singletonList(UPDATE_CHECK));
        final Outcome outcome = LocalStartTest.run(folder, SETTINGS, LocalStartTest.playback(
                folder.resolve("calls.jsonl"), reports, Collections.singletonList(
                        new StartResult(true, null, Collections.<String>emptyList()))));
        assertAll(
                () -> assertThat(outcome.isFinished()).isTrue(),
                () -> assertThat(outcome.getStarts()).containsExactly("launch 1: ready, 0 new calls blocked"),
                () -> assertThat(outcome.getMessage()).isEqualTo("finished: ready, and stayed so, with no call"
                        + " blocked\n  Kept refused, as the settings say:\n  tcp www.terracotta.org:80 (from"
                        + " (unknown))"));
    }
}
