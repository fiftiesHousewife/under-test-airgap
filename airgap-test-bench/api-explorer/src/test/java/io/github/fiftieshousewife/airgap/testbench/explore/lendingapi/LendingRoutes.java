package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingTables;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

// The lending API's routes, each by its method and its path, a variable in braces, run by its handler, whose name the
// routes record holds as the agent writes an application's routes once it has started
final class LendingRoutes {

    private static final Map<String, List<String>> BODY_FIELDS = Map.of(
            "POST /api/offices", List.of("name"),
            "POST /api/clients", List.of("officeId", "name"),
            "POST /api/loanproducts", List.of("name", "shortName"),
            "POST /api/loans", List.of("clientId", "productId", "principal"),
            "POST /api/loans/{loanId}/charges", List.of("amount"));
    private final Map<String, Served> served = new LinkedHashMap<>();

    LendingRoutes(final LendingTables tables, final LendingRecord record) {
        final LendingRepositories rows = new LendingRepositories(tables, record);
        final Loans loans = Loans.builder().clients(rows.clients).products(rows.products).loans(rows.loans).build();
        final Charges charges = new Charges(rows.loans, rows.charges);
        served.put("POST /api/offices", new Served(Offices.class, "create",
                (ignoredPath, body) -> new Offices(rows.offices).create(body)));
        served.put("POST /api/clients", new Served(Clients.class, "create",
                (ignoredPath, body) -> new Clients(rows.offices, rows.clients).create(body)));
        served.put("POST /api/loanproducts", new Served(Products.class, "create",
                (ignoredPath, body) -> new Products(rows.products).create(body)));
        served.put("POST /api/loans", new Served(Loans.class, "create", (ignoredPath, body) -> loans.create(body)));
        served.put("GET /api/loans/{loanId}", new Served(Loans.class, "read",
                (path, ignoredBody) -> loans.read(id(path, "loanId"))));
        served.put("DELETE /api/loans/{loanId}", new Served(Loans.class, "delete",
                (path, ignoredBody) -> loans.delete(id(path, "loanId"))));
        served.put("POST /api/loans/{loanId}/charges", new Served(Charges.class, "create",
                (path, body) -> charges.create(id(path, "loanId"), body)));
    }

    // The handler of the route sent, such as POST /api/loans/100/charges, given its body, its path's variables bound
    Optional<Function<String, String>> handler(final String sent) {
        return served.entrySet()
                .stream()
                .map(each -> bound(each.getKey(), sent).map(path -> handled(each.getValue(), path)))
                .flatMap(Optional::stream)
                .findFirst();
    }

    // Each route, as a line of the routes record: its framework, its method, its path, the method it runs and the
    // fields a JSON body holds
    void write(final Path routes) throws IOException {
        final List<String> lines = served.entrySet().stream()
                .map(each -> JsonWriting.of(line(each.getKey(), each.getValue())))
                .collect(Collectors.toList());
        Files.write(routes, lines, StandardCharsets.UTF_8);
    }

    private static Function<String, String> handled(final Served route, final Map<String, String> path) {
        return body -> route.handler().handle(path, body);
    }

    // The path's variables, where the route sent is the route given with a value in each of its variables' places
    private static Optional<Map<String, String>> bound(final String route, final String sent) {
        final String[] parts = route.split("[ /]");
        final String[] sentParts = sent.split("[ /]");
        if (parts.length != sentParts.length) {
            return Optional.empty();
        }
        final Map<String, String> path = new HashMap<>();
        final boolean matched = IntStream.range(0, parts.length)
                .allMatch(at -> parts[at].startsWith("{") ? path.put(variable(parts[at]), sentParts[at]) == null
                        : parts[at].equals(sentParts[at]));
        return matched ? Optional.of(path) : Optional.empty();
    }

    private static String variable(final String part) {
        return part.substring(1, part.length() - 1);
    }

    private static Map<String, Object> line(final String route, final Served handler) {
        final List<String> body = BODY_FIELDS.getOrDefault(route, List.of());
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("framework", "spring-mvc");
        line.put("method", route.split(" ", 2)[0]);
        line.put("path", route.split(" ", 2)[1]);
        line.put("fields", List.of());
        line.put("selectors", List.of());
        line.put("handler", String.format(Locale.ROOT, "%s.%s", handler.owner().getName(), handler.method()));
        line.put("json_body", !body.isEmpty());
        line.put("body_fields", body);
        return line;
    }

    // A path's variable as a handler's parameter takes it; a value that isn't a number fails as a framework's does
    private static Long id(final Map<String, String> path, final String variable) {
        return Long.valueOf(path.get(variable));
    }

    interface Handler {
        String handle(Map<String, String> path, String body);
    }

    private record Served(Class<?> owner, String method, Handler handler) {
    }
}
