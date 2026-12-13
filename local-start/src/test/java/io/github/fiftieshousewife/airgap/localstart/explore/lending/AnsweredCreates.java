package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import com.sun.net.httpserver.HttpExchange;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.ThrownRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// The small lending API's creates at the top level, by path: a failure their code throws recorded as the agent records
// an application's, by the request's id, any other exception a 500 as a servlet container gives, and each answer kept
// as its status, path, body and response
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
final class AnsweredCreates {

    private final List<String> answers = Collections.synchronizedList(new ArrayList<>());
    private final ThrownRecord thrown;
    private final Map<String, Create> creates;

    AnsweredCreates(final ThrownRecord thrown, final Map<String, Create> creates) {
        this.thrown = thrown;
        this.creates = creates;
    }

    // The answer, if the path is one of the creates
    Optional<Response> answer(final String path, final HttpExchange exchange) throws IOException {
        final Create create = creates.get(path);
        if (create == null) {
            return Optional.empty();
        }
        final Map<?, ?> body = BodyValues.of(exchange);
        Response made;
        try {
            made = create.made(body);
        } catch (Response.Rejected rejected) {
            thrown.write(exchange.getRequestHeaders().getFirst(ServerFaults.ID_HEADER), rejected);
            made = rejected.response();
        } catch (RuntimeException unhandled) {
            thrown.write(exchange.getRequestHeaders().getFirst(ServerFaults.ID_HEADER), unhandled);
            made = Response.serverError();
        }
        answers.add(String.format(Locale.ROOT, "%d %s %s -> %s", made.getStatus(), path, JsonWriting.of(body),
                made.getBody()));
        return Optional.of(made);
    }

    List<String> served() {
        return new ArrayList<>(answers);
    }
}
