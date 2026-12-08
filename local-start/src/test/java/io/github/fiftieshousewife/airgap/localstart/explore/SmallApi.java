package io.github.fiftieshousewife.airgap.localstart.explore;

import com.sun.net.httpserver.HttpExchange;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

// A small API for the explorer's tests, which serves its OpenAPI document at /v3/api-docs and answers only a request
// with its tenant's header: creating a client, given a name, answers its id, 7; the client of that id is found and
// deleted. Each statement it "sends" is a line in the record.
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
final class SmallApi implements TestApplications.Application {

    private static final Map<String, String> STATEMENTS = new HashMap<>();

    static {
        STATEMENTS.put("GET /api/clients/7", "client-found");
        STATEMENTS.put("DELETE /api/clients/7", "client-deleted");
    }

    private static void reply(final HttpExchange exchange, final Path record) throws IOException {
        if ("/v3/api-docs".equals(exchange.getRequestURI().getPath())) {
            respond(exchange, 200, document());
            return;
        }
        if (!"default".equals(exchange.getRequestHeaders().getFirst("X-Tenant"))) {
            respond(exchange, 401, "");
            return;
        }
        final String done = done(exchange);
        if (done.isEmpty()) {
            respond(exchange, 404, "");
            return;
        }
        TestApplications.sent(record, done);
        respond(exchange, 200, "client-created".equals(done) ? "{\"clientId\":7}" : "{}");
    }

    // The statement the request makes the application send, or empty if it found nothing to act on
    private static String done(final HttpExchange exchange) throws IOException {
        final String request = exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath();
        if (!"POST /api/clients".equals(request)) {
            return STATEMENTS.getOrDefault(request, "");
        }
        final Object name = ((Map<?, ?>) JsonText.parse(new String(TestApplications.readAll(
                exchange.getRequestBody()), StandardCharsets.UTF_8))).get("name");
        return name instanceof String && !((String) name).isEmpty() ? "client-created" : "";
    }

    private static String document() throws IOException {
        try (InputStream in = SmallApi.class.getResourceAsStream("small-api.json")) {
            return new String(TestApplications.readAll(in), StandardCharsets.UTF_8);
        }
    }

    private static void respond(final HttpExchange exchange, final int status, final String text) throws IOException {
        final byte[] body = text.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    // Explores the API with the tenant's header the settings give, or replays the behaviours approved
    static void explore(final Path folder, final File approved) throws IOException, InterruptedException {
        TestApplications.explore(folder, approved, new SmallApi());
    }

    @Override
    public void answer(final HttpExchange exchange, final Path record) throws IOException {
        reply(exchange, record);
    }

    @Override
    public String settings(final int port) {
        return "{\"base\": \"http://127.0.0.1:" + port + "\", \"start\": [\"/\"], \"headers\":"
                        + " {\"X-Tenant\": \"default\"}, \"patience_per_route\": 3, \"requests_per_route\": 10}";
    }
}
