package io.github.fiftieshousewife.airgap.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.console.Steps;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;

// What the loop is doing now goes to Gradle's status area, never into the lines; every line still reaches them
class StatusAreaTest {

    @Test
    void passesEveryLineOnAndKeepsWhatTheLoopIsDoingNowOutOfThem() {
        final List<String> lines = new ArrayList<>();
        final StatusArea status = new StatusArea(new Steps(lines::add), ProjectBuilder.builder().build());
        status.began(1);
        status.now("starting the application");
        status.row("[ok] ready, 0 new calls blocked");
        status.bar("explore", 0.5, "10 requests");
        status.ended("finished", Collections.singletonList("finished: ready"));
        assertThat(lines).filteredOn(line -> line.startsWith("-- ") || line.startsWith("  [")
                || line.startsWith("  explore") || line.startsWith("| f")).containsExactly(
                "-- launch 1 ------------------------------------------------------------",
                "  [ok] ready, 0 new calls blocked",
                "  explore  [###############...............]  50%  10 requests",
                "| finished: ready" + " ".repeat(81) + " |");
    }
}
