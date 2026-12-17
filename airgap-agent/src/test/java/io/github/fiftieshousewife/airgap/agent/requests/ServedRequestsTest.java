package io.github.fiftieshousewife.airgap.agent.requests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.ArrayList;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each exception a request with an id meets is kept once, under its id, with its deepest cause's frame and its causes;
// an exception met with no request entered, or in a request the explorer didn't send, isn't kept; nor is one whose
// message throws, which goes no further than the agent
class ServedRequestsTest {

    @TempDir
    Path folder;

    @Test
    void keepsEachExceptionARequestWithAnIdMeetsOnce() throws IOException {
        ServedRequests.open(folder.resolve("calls.jsonl"), "test-bench");
        final IllegalStateException failed = new IllegalStateException("no row",
                new IllegalArgumentException("id 7"));
        ServedRequests.caught(failed);
        ServedRequests.entered(new Request(null));
        ServedRequests.caught(failed);
        ServedRequests.left(null);
        ServedRequests.entered(new Request("412"));
        ServedRequests.entered(new Request("412"));
        ServedRequests.caught("a handler", failed);
        ServedRequests.left(failed);
        ServedRequests.left(null);
        final List<String> lines = Files.readAllLines(folder.resolve("calls-requests.jsonl"), StandardCharsets.UTF_8);
        assertThat(lines).singleElement().asString().startsWith("{\"id\":\"412\",\"class\":\"java.lang"
                + ".IllegalStateException\",\"message\":\"no row\",\"at\":\"" + ServedRequestsTest.class.getName())
                .contains("\"causes\":[\"java.lang.IllegalArgumentException: id 7\"],\"frames\":[");
    }

    @Test
    void leavesTheApplicationsHandlerAloneWhenAnExceptionsMessageThrows() throws IOException {
        ServedRequests.open(folder.resolve("calls.jsonl"), "test-bench");
        ServedRequests.entered(new Request("413"));
        ServedRequests.caught(new Unreadable());
        ServedRequests.left(null);
        assertThat(folder.resolve("calls-requests.jsonl")).doesNotExist();
    }

    @Test
    @DisplayName("A listener that throws as a request ends fails neither the request nor the listeners after it")
    void tellsEachListenerWhenAnEarlierOneThrows() {
        final List<String> told = new ArrayList<>();
        ServedRequests.whenEnded(id -> {
            if ("414".equals(id)) {
                throw new NoClassDefFoundError("a class the listener can't link");
            }
        });
        ServedRequests.whenEnded(id -> told.add(id));
        ServedRequests.open(folder.resolve("calls.jsonl"), "test-bench");
        ServedRequests.entered(new Request("414"));
        ServedRequests.left(null);
        assertThat(told).containsExactly("414");
    }

    @Test
    @DisplayName("The JVM's own failure in a listener, such as running out of memory, still reaches the application")
    void letsTheJvmsOwnFailuresThrough() {
        ServedRequests.whenEnded(id -> {
            if ("415".equals(id)) {
                throw new OutOfMemoryError("the JVM's own");
            }
        });
        ServedRequests.open(folder.resolve("calls.jsonl"), "test-bench");
        ServedRequests.entered(new Request("415"));
        assertThatThrownBy(() -> ServedRequests.left(null)).isInstanceOf(OutOfMemoryError.class);
    }

    private static final class Unreadable extends IllegalStateException {
        private static final long serialVersionUID = 1L;

        @Override
        public String getMessage() {
            throw new UnsupportedOperationException("a message read from a closed session");
        }
    }

    public static final class Request {

        private final String id;

        Request(final String id) {
            this.id = id;
        }

        public String getHeader(final String name) {
            return ServedRequests.ID_HEADER.equals(name) ? id : null;
        }
    }
}
