package io.github.fiftieshousewife.airgap.testbench.explore.lending;

import com.sun.net.httpserver.HttpExchange;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.ComparisonRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.ServerError;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.ThrownRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.servers.SuppressForbidden;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The small lending API's creates at the top level, by path: a failure their code throws recorded as the agent records
// an application's, by the request's id, any other exception a 500 as a servlet container gives, and each answer kept
// as its status, path, body and response. A command on one row is a create registered at its path ending {id}, and is
// handed the row's id as the body's id
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
final class AnsweredCreates {

    private static final Pattern ON_ONE_ROW = Pattern.compile("(.+)/(\\d+)");
    private final List<String> answers = Collections.synchronizedList(new ArrayList<>());
    private final ThrownRecord thrown;
    private final ComparisonRecord compared;
    private final Map<String, Create> creates;

    AnsweredCreates(final ThrownRecord thrown, final ComparisonRecord compared, final Map<String, Create> creates) {
        this.thrown = thrown;
        this.compared = compared;
        this.creates = creates;
    }

    // The answer, if the path is one of the creates
    Optional<Response> answer(final String path, final HttpExchange exchange) throws IOException {
        final Matcher row = ON_ONE_ROW.matcher(path);
        final boolean onRow = !creates.containsKey(path) && row.matches();
        final Create create = creates.get(onRow ? row.group(1) + "/{id}" : path);
        if (create == null) {
            return Optional.empty();
        }
        final Map<Object, Object> body = new LinkedHashMap<>(BodyValues.of(exchange));
        if (onRow) {
            body.put("id", row.group(2));
        }
        final Response made = made(create, body, exchange);
        answers.add(String.format(Locale.ROOT, "%d %s %s -> %s", made.getStatus(), path, JsonWriting.of(body),
                made.getBody()));
        return Optional.of(made);
    }

    // The create's response: a failure its code throws recorded by the request's id, and any other exception a 500
    private Response made(final Create create, final Map<?, ?> body, final HttpExchange exchange) throws IOException {
        compared.serving(exchange.getRequestHeaders().getFirst(ServerFaults.ID_HEADER));
        try {
            return create.made(body);
        } catch (Response.Rejected rejected) {
            thrown.write(exchange.getRequestHeaders().getFirst(ServerFaults.ID_HEADER), rejected);
            return rejected.response();
        } catch (RuntimeException unhandled) {
            thrown.write(exchange.getRequestHeaders().getFirst(ServerFaults.ID_HEADER), unhandled);
            return ServerError.response();
        }
    }

    // Any request ended, a create or not: its comparisons completed, as the agent completes each request's
    void ended(final HttpExchange exchange) throws IOException {
        compared.ended(exchange.getRequestHeaders().getFirst(ServerFaults.ID_HEADER));
    }

    List<String> served() {
        return new ArrayList<>(answers);
    }
}
