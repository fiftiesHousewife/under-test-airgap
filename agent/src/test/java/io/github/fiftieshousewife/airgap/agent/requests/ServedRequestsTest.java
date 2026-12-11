package io.github.fiftieshousewife.airgap.agent.requests;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
        ServedRequests.open(folder.resolve("calls.jsonl"), "local-start");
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
                .endsWith("\"causes\":[\"java.lang.IllegalArgumentException: id 7\"]}");
    }

    @Test
    void leavesTheApplicationsHandlerAloneWhenAnExceptionsMessageThrows() throws IOException {
        ServedRequests.open(folder.resolve("calls.jsonl"), "local-start");
        final IllegalStateException unreadable = new IllegalStateException() {
            private static final long serialVersionUID = 1L;

            @Override
            public String getMessage() {
                throw new UnsupportedOperationException("a message read from a closed session");
            }
        };
        ServedRequests.entered(new Request("413"));
        ServedRequests.caught(unreadable);
        ServedRequests.left(null);
        assertThat(folder.resolve("calls-requests.jsonl")).doesNotExist();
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
