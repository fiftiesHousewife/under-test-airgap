package io.github.fiftieshousewife.airgap.localstart.console;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class StepsTest {

    // Two launches, the explorer's progress and the ending, as the loop prints them
    private static List<String> printed() {
        final List<String> lines = new ArrayList<>();
        final Steps steps = new Steps(lines::add);
        steps.began(1);
        steps.row("[x] db.example.invalid:1521 -> stood in: spring.datasource.url");
        steps.began(2);
        steps.row("[ok] ready, 0 new refused");
        steps.bar("explore", 0.25, "50 requests, 12 new statements");
        steps.bar("explore", 1.5, "200 requests");
        steps.ended("finished", Arrays.asList("finished: ready, and stayed so, with no call refused\n  Kept refused:"
                + "\n  tcp www.example.invalid:80", "[+] accepted an inferred schema for orders-db"));
        return lines;
    }

    @Test
    void printsEachStartWithWhatHappenedIndentedThenHowTheLoopEnded() {
        assertThat(printed()).containsExactly(
                "launch 1",
                "  [x] db.example.invalid:1521 -> stood in: spring.datasource.url",
                "launch 2",
                "  [ok] ready, 0 new refused",
                "  explore [####-----------] 50 requests, 12 new statements",
                "  explore [###############] 200 requests",
                "finished: ready, and stayed so, with no call refused",
                "    Kept refused:",
                "    tcp www.example.invalid:80",
                "  [+] accepted an inferred schema for orders-db");
    }
}
