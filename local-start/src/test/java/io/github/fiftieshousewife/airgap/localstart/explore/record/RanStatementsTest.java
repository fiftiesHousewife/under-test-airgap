package io.github.fiftieshousewife.airgap.localstart.explore.record;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

// A statement that ran only on a thread other than the one that ran the most in a request's lines, such as an event
// handler writing after the response, isn't the request's; one whose thread the record doesn't hold is
class RanStatementsTest {

    private static String ran(final String id, final String thread) {
        return "{\"line\":\"ran\",\"id\":\"" + id + "\"}\n{\"line\":\"values\",\"id\":\"" + id
                + "\",\"how\":\"execute\",\"thread\":\"" + thread + "\"}";
    }

    @Test
    void leavesOutStatementsThatRanOnlyOnABackgroundThread() {
        final RanStatements statements = new RanStatements();
        Arrays.asList(ran("select-loan", "http-nio-8080-exec-3"), ran("insert-command", "http-nio-8080-exec-3"),
                ran("insert-notification", "EventHandler-1"), "{\"line\":\"ran\",\"id\":\"no-thread\"}",
                "{\"line\":\"ran\",\"id\":\"insert-mapping\",\"thread\":\"EventHandler-1\"}")
                .forEach(lines -> Arrays.asList(lines.split("\n")).forEach(statements::read));
        assertThat(statements.ofTheRequest()).containsExactly("select-loan", "insert-command", "no-thread");
    }
}
