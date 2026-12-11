package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import com.sun.net.httpserver.HttpExchange;
import io.github.fiftieshousewife.airgap.localstart.explore.TestApplications;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A small lending API for the explorer's tests, written as a real one behaves: its document at /v3/api-docs, clients
// and loan products to create, loans that need both, found by id or by external id, and deleted by id
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
final class SmallLending implements TestApplications.Application {

    private static final Pattern LOAN = Pattern.compile("/api/loans/([^/]+)");
    private static final Pattern APPROVED = Pattern.compile("/api/loans/([^/]+)/approved-amount");
    private static final Pattern EXTERNAL = Pattern.compile("/api/loans/external-id/([^/]+)");
    private static final Pattern CHARGES = Pattern.compile("/api/loans/([^/]+)/charges");
    private static final Pattern CHARGE = Pattern.compile("/api/loans/([^/]+)/charges/([^/]+)");
    private final List<String> targets;
    private Lending lending;
    private LoanCharges charges;
    private Originators originators;

    SmallLending(final String... targets) {
        this.targets = Arrays.asList(targets);
    }

    @Override
    public void answer(final HttpExchange exchange, final Path record) throws IOException {
        if (lending == null) {
            final LendingRecord lines = new LendingRecord(record);
            lending = new Lending(lines);
            charges = new LoanCharges(lending, lines);
            originators = new Originators(lines);
        }
        final String path = exchange.getRequestURI().getPath();
        if ("/v3/api-docs".equals(path)) {
            respond(exchange, 200, document());
            return;
        }
        final Response response = handled(exchange.getRequestMethod(), path, exchange);
        respond(exchange, response.getStatus(), response.getBody());
    }

    private Response handled(final String method, final String path, final HttpExchange exchange) throws IOException {
        if ("POST".equals(method)) {
            return posted(path, exchange);
        }
        if ("GET".equals(method)) {
            return read(path);
        }
        final Matcher loan = LOAN.matcher(path);
        return "DELETE".equals(method) && loan.matches() ? lending.deleteLoan(loan) : Response.notFound();
    }

    private Response posted(final String path, final HttpExchange exchange) throws IOException {
        final Matcher charge = CHARGE.matcher(path);
        if ("/api/originators".equals(path)) {
            return originators.create(body(exchange));
        }
        return charge.matches() ? charges.command(charge, exchange.getRequestURI().getQuery())
                : created(path, body(exchange));
    }

    private Response read(final String path) throws IOException {
        final Matcher charge = CHARGE.matcher(path);
        if (charge.matches()) {
            return charges.read(charge);
        }
        final Matcher external = EXTERNAL.matcher(path);
        if (external.matches()) {
            return lending.loanByExternalId(external);
        }
        final Matcher approved = APPROVED.matcher(path);
        if (approved.matches()) {
            return lending.loan(approved);
        }
        final Matcher loan = LOAN.matcher(path);
        return loan.matches() ? lending.loan(loan) : Response.notFound();
    }

    private Response created(final String path, final Map<?, ?> body) throws IOException {
        switch (path) {
            case "/api/clients":
                return lending.createClient(body);
            case "/api/loanproducts":
                return lending.createProduct(body);
            case "/api/loans":
                return lending.createLoan(body);
            default:
                final Matcher loan = CHARGES.matcher(path);
                return loan.matches() ? charges.create(loan, body) : Response.notFound();
        }
    }

    private static Map<?, ?> body(final HttpExchange exchange) throws IOException {
        final String text = new String(TestApplications.readAll(exchange.getRequestBody()), StandardCharsets.UTF_8);
        final Object parsed = text.isEmpty() ? null : JsonText.parse(text);
        return parsed instanceof Map ? (Map<?, ?>) parsed : Collections.emptyMap();
    }

    private static String document() throws IOException {
        try (InputStream in = SmallLending.class.getResourceAsStream("small-lending.json")) {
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

    @Override
    public String settings(final int port) {
        final Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("base", String.format(Locale.ROOT, "http://127.0.0.1:%d", port));
        settings.put("start", Collections.singletonList("/v3/api-docs"));
        settings.put("patience_per_route", 3);
        settings.put("requests_per_route", 10);
        settings.put("routes", targets);
        return JsonWriting.of(settings);
    }
}
