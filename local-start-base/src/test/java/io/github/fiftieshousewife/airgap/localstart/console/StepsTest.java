package io.github.fiftieshousewife.airgap.localstart.console;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

// The loop's console: airgap's banner once, a ruled heading for each start, what happened indented below with a bar
// for each measure, and how the loop ended, in a box
class StepsTest {

    // Two launches, the explorer's progress and the ending, as the loop prints them
    private static List<String> printed() {
        final List<String> lines = new ArrayList<>();
        final Steps steps = new Steps(lines::add);
        steps.began(1);
        steps.row("[x] db.example.invalid:1521 -> stood in: spring.datasource.url");
        steps.began(2);
        steps.row("[ok] ready, 0 new calls blocked");
        steps.bar("explore", 0.25, "50 requests, 12 new statements");
        steps.bar("explore", 1.5, "200 requests");
        steps.ended("finished", Arrays.asList("finished: ready, and stayed so, with no call blocked\n  Kept refused:"
                + "\n  tcp www.example.invalid:80", "[+] accepted an inferred schema for orders-db"));
        return lines;
    }

    @Test
    void printsTheBannerThenEachStartWithWhatHappenedIndentedThenHowTheLoopEnded() {
        final List<String> printed = printed();
        assertThat(printed.subList(Banner.LINES.size(), printed.size())).containsExactly(
                "-- launch 1 ------------------------------------------------------------",
                "  [x] db.example.invalid:1521 -> stood in: spring.datasource.url",
                "-- launch 2 ------------------------------------------------------------",
                "  [ok] ready, 0 new calls blocked",
                "  explore  [########......................]  25%  50 requests, 12 new statements",
                "  explore  [##############################] 100%  200 requests",
                "",
                "+" + "-".repeat(98) + "+",
                "| finished: ready, and stayed so, with no call blocked" + " ".repeat(44) + " |",
                "+" + "-".repeat(98) + "+",
                "    Kept refused:",
                "    tcp www.example.invalid:80",
                "  [+] accepted an inferred schema for orders-db");
    }

    @Test
    void printsTheBannerOnceBeforeTheFirstStart() {
        assertThat(printed().subList(0, Banner.LINES.size())).isEqualTo(Banner.LINES);
    }

    @Test
    void breaksAWordLongerThanTheBoxInsideIt() {
        final String path = "/private/var/folders/" + "x".repeat(150);
        assertThat(Steps.wrapped("in " + path)).containsExactly("in", path.substring(0, 96), path.substring(96));
    }
}
