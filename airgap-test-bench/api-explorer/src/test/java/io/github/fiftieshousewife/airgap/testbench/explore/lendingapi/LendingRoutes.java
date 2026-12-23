package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Client;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.ClientRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Loan;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.LoanRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Office;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.OfficeRepository;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.Product;
import io.github.fiftieshousewife.airgap.testbench.explore.lendingapi.LendingRows.ProductRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;

// The lending API's creates, each by its method and path, run by its handler, whose name the routes record holds as
// the agent writes an application's routes once it has started
final class LendingRoutes {

    private static final Map<String, List<String>> BODY_FIELDS = Map.of(
            "POST /api/offices", List.of("name"),
            "POST /api/clients", List.of("officeId", "name"),
            "POST /api/loanproducts", List.of("name", "shortName"),
            "POST /api/loans", List.of("clientId", "productId", "principal"));
    private final Map<String, Function<String, String>> handlers = new LinkedHashMap<>();
    private final Map<String, Class<?>> owners = new LinkedHashMap<>();

    LendingRoutes(final LendingTables tables, final LendingRecord record) {
        final BiFunction<String, Function<Map<String, Object>, Object>, TableRepositories> table = (name, rows) ->
                TableRepositories.builder().table(name).tables(tables).record(record).rows(rows).build();
        final OfficeRepository offices = table.apply("m_office",
                row -> new Office(id(row, "m_office"), text(row, "m_office.name"))).as(OfficeRepository.class);
        final ClientRepository clients = table.apply("m_client",
                row -> new Client(id(row, "m_client"), id(row, "m_client.office"), text(row, "m_client.name")))
                .as(ClientRepository.class);
        final ProductRepository products = table.apply("m_product_loan",
                row -> new Product(id(row, "m_product_loan"), text(row, "m_product_loan.name"),
                        text(row, "m_product_loan.short_name"))).as(ProductRepository.class);
        final LoanRepository loans = table.apply("m_loan",
                row -> new Loan(id(row, "m_loan"), id(row, "m_loan.client"), id(row, "m_loan.product")))
                .as(LoanRepository.class);
        add("POST /api/offices", Offices.class, new Offices(offices)::create);
        add("POST /api/clients", Clients.class, new Clients(offices, clients)::create);
        add("POST /api/loanproducts", Products.class, new Products(products)::create);
        add("POST /api/loans", Loans.class, Loans.builder().clients(clients).products(products).loans(loans).build()
                ::create);
    }

    Optional<Function<String, String>> handler(final String route) {
        return Optional.ofNullable(handlers.get(route));
    }

    // Each route, as a line of the routes record: its framework, its method, its path, the method it runs and the
    // fields its JSON body holds
    void write(final Path routes) throws IOException {
        final List<String> lines = owners.entrySet().stream()
                .map(each -> JsonWriting.of(line(each.getKey(), each.getValue())))
                .collect(Collectors.toList());
        Files.write(routes, lines, StandardCharsets.UTF_8);
    }

    private void add(final String route, final Class<?> owner, final Function<String, String> handler) {
        handlers.put(route, handler);
        owners.put(route, owner);
    }

    private static Map<String, Object> line(final String route, final Class<?> owner) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("framework", "spring-mvc");
        line.put("method", route.split(" ", 2)[0]);
        line.put("path", route.split(" ", 2)[1]);
        line.put("fields", List.of());
        line.put("selectors", List.of());
        line.put("handler", String.format(Locale.ROOT, "%s.create", owner.getName()));
        line.put("json_body", true);
        line.put("body_fields", BODY_FIELDS.get(route));
        return line;
    }

    // A key column's value: the row's id, or the id the row's column of the name given with _id holds
    private static long id(final Map<String, Object> row, final String column) {
        return ((Number) row.get(column.contains(".") ? column + "_id" : column + ".id")).longValue();
    }

    private static String text(final Map<String, Object> row, final String column) {
        return String.valueOf(row.get(column));
    }
}
