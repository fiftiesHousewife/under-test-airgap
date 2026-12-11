package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// Every try at every operation of a document holding each shape of path (one part and two, an id and an external id,
// a choice, a part with no schema, a part a body field shares the name of) fills each part of its path, whatever the
// responses before it corrected
class EveryPathFilledTest {

    @Test
    void fillsEachPartOfEveryPathInEveryTryWhateverTheResponsesCorrected() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("path-shapes.json");
                Scanner read = new Scanner(in, StandardCharsets.UTF_8.name()).useDelimiter("\\A")) {
            assertThat(PathsAlwaysFilled.unfilledIn(read.next(), 40)).isEmpty();
        }
    }

    // Sends each operation an API document describes through the explorer's request building, try after try,
    // responding to each try with a response that corrects what it sent: every field it sent named as one it can't
    // take beside the others, as not valid, as missing, and every value it sent as the id of a row that isn't there.
    // Lists each try whose address still holds a path part in braces, which the explorer can't send.
    static final class PathsAlwaysFilled {

        private static final List<Function<Map<String, String>, String>> RESPONSES = Arrays.asList(
                sent -> errors(sent, "cannot also be provided"),
                sent -> errors(sent, "is invalid"),
                sent -> errors(sent, "is mandatory"),
                sent -> sent.values().stream().map(value -> "Thing with identifier " + value + " does not exist")
                        .collect(Collectors.joining("\", \"developerMessage\": \"", "{\"developerMessage\": \"",
                                "\"}")));

        private PathsAlwaysFilled() {
        }

        static List<String> unfilledIn(final String document, final int tries) throws IOException {
            final List<String> unfilled = new ArrayList<>();
            for (final Operation operation : ApiDocument.operations(document, Urls.of("http://localhost:8080/"))) {
                final Route route = Requests.of(operation, Collections.emptySet());
                final Candidates candidates = CandidatesTest.of(Collections.emptyMap());
                for (int at = 0; at < tries; at++) {
                    final Map<String, String> sent = candidates.forTry(route);
                    final URL address = operation.sent(sent).getUrl();
                    if (!Urls.unfilled(address.getPath()).isEmpty()) {
                        unfilled.add(operation.key() + ", try " + at + ": " + Urls.shown(address.getPath()));
                    }
                    corrected(candidates, route, sent);
                }
            }
            return unfilled;
        }

        // The response to the route's next try, by how many it has had
        private static void corrected(final Candidates candidates, final Route route, final Map<String, String> sent) {
            final int at = route.getTries();
            final String body = RESPONSES.get(at % RESPONSES.size()).apply(sent);
            final int status = at % RESPONSES.size() == RESPONSES.size() - 1 ? 404 : 400;
            candidates.correctionsIn(route, new Page(route.getUrl(), status, body), sent);
            route.tried(0, status);
        }

        private static String errors(final Map<String, String> sent, final String saying) {
            return sent.keySet().stream().map(name -> "{\"parameterName\": \"" + name + "\", \"developerMessage\":"
                    + " \"The parameter `" + name + "` " + saying + "\"}")
                    .collect(Collectors.joining(", ", "{\"errors\": [", "]}"));
        }
    }
}
