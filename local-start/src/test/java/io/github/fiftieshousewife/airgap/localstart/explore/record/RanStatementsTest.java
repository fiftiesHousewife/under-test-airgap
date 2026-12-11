package io.github.fiftieshousewife.airgap.localstart.explore.record;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

// A statement that ran only on a thread other than the one that ran the most in a request's lines, such as an event
// handler writing after the response, isn't the request's; one whose thread the record doesn't hold is. A background
// thread still running into the next request's lines stays background there, though it ran more statements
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

    @Test
    void keepsABackgroundThreadStillRunningOutOfTheNextRequest() {
        final RanStatements first = new RanStatements();
        Arrays.asList(ran("insert-center", "http-1"), ran("insert-center", "http-1"), ran("insert-event", "Events-7"))
                .forEach(lines -> Arrays.asList(lines.split("\n")).forEach(first::read));
        final RanStatements next = first.next();
        Arrays.asList(ran("insert-event", "Events-7"), ran("insert-mapping", "Events-7"), ran("select", "http-2"))
                .forEach(lines -> Arrays.asList(lines.split("\n")).forEach(next::read));
        assertThat(next.ofTheRequest()).containsExactly("select");
    }

    @Test
    void takesTheThreadTheAgentMarkedAsServingTheRequest() {
        final RanStatements statements = new RanStatements();
        Arrays.asList(ran("insert-job", "Scheduler-1"), ran("insert-params", "Scheduler-1"),
                "{\"line\":\"ran\",\"id\":\"select\",\"thread\":\"http-1\",\"request\":true}")
                .forEach(lines -> Arrays.asList(lines.split("\n")).forEach(statements::read));
        assertThat(statements.ofTheRequest()).containsExactly("select");
    }

    // Once the agent has marked a request's statements, a request with none marked ran none of its own: a scheduled
    // job's statements while it was served are all background work
    @Test
    void takesNoStatementForARequestThatRanNoneOnceTheAgentMarksThem() {
        final RanStatements first = new RanStatements();
        Arrays.asList("{\"line\":\"ran\",\"id\":\"select\",\"thread\":\"http-1\",\"request\":true}")
                .forEach(first::read);
        final RanStatements next = first.next();
        Arrays.asList(ran("insert-job", "Scheduler-1"), ran("insert-params", "Scheduler-1"))
                .forEach(lines -> Arrays.asList(lines.split("\n")).forEach(next::read));
        assertThat(next.ofTheRequest()).isEmpty();
    }
}
