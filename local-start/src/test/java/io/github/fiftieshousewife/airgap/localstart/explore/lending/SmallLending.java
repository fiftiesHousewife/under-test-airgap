package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import com.sun.net.httpserver.HttpExchange;
import io.github.fiftieshousewife.airgap.localstart.explore.TestApplications;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.products.Products;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.products.WorkingCapitalProducts;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Create;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.shared.ThrownRecord;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A small lending API for the explorer's tests, written as a real one behaves: its document at /v3/api-docs, clients
// and loan products to create, loans that need both, found by id or by external id, and deleted by id
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
public final class SmallLending implements TestApplications.Application {

    private static final Pattern LOAN = Pattern.compile("/api/loans/([^/]+)");
    private static final Pattern APPROVED = Pattern.compile("/api/loans/([^/]+)/approved-amount");
    private static final Pattern EXTERNAL = Pattern.compile("/api/loans/external-id/([^/]+)");
    private static final Pattern CHARGES = Pattern.compile("/api/loans/([^/]+)/charges");
    private static final Pattern CHARGE = Pattern.compile("/api/loans/([^/]+)/charges/([^/]+)");
    private final List<String> targets;
    private final LendingTables tables;
    private Lending lending;
    private LoanCharges charges;
    private Originators originators;
    private AnsweredCreates answered;

    public SmallLending(final String... targets) {
        this.targets = Arrays.asList(targets);
        try {
            this.tables = new LendingTables();
        } catch (SQLException unmade) {
            throw new IllegalStateException(unmade);
        }
    }

    private Map<String, Create> creates(final LendingRecord lines) {
        final Map<String, Create> creates = new HashMap<>();
        creates.put("/api/clients", lending::createClient);
        creates.put("/api/loanproducts", new Products(tables, lines)::create);
        creates.put("/api/working-capital-loan-products", new WorkingCapitalProducts(tables, lines)::create);
        creates.put("/api/loans", lending::createLoan);
        creates.put("/api/client-notes", new Notes(tables, lines)::create);
        creates.put("/api/client-visits", new Visits(tables, lines)::create);
        creates.put("/api/invitation-acceptances", new Invitations(tables, lines)::accept);
        creates.put("/api/templates", new Templates(tables, lines)::create);
        return creates;
    }

    // Each top-level create it answered: the status, the path, the body and the response
    public List<String> served() {
        return answered == null ? Collections.emptyList() : answered.served();
    }

    // Its tables' database in memory, which a test serves over H2's TCP server as the agent serves a stand-in's
    public String databaseName() {
        return tables.databaseName();
    }

    @Override
    public void answer(final HttpExchange exchange, final Path record) throws IOException {
        if (lending == null) {
            final LendingRecord lines = new LendingRecord(record);
            lending = new Lending(tables, lines);
            charges = new LoanCharges(lending, lines);
            originators = new Originators(lines);
            answered = new AnsweredCreates(new ThrownRecord(record), creates(lines));
        }
        final String path = exchange.getRequestURI().getPath();
        if ("/v3/api-docs".equals(path)) {
            TestApplications.respond(exchange, 200,
                    TestApplications.resource(SmallLending.class, "small-lending.json"));
            return;
        }
        final Response response = handled(exchange.getRequestMethod(), path, exchange);
        TestApplications.respond(exchange, response.getStatus(), response.getBody());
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
            return originators.create(BodyValues.of(exchange));
        }
        return charge.matches() ? charges.command(charge, exchange.getRequestURI().getQuery())
                : created(path, exchange);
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

    private Response created(final String path, final HttpExchange exchange) throws IOException {
        final Optional<Response> made = answered.answer(path, exchange);
        if (made.isPresent()) {
            return made.get();
        }
        final Matcher loan = CHARGES.matcher(path);
        return loan.matches() ? charges.create(loan, BodyValues.of(exchange)) : Response.notFound();
    }

    @Override
    public String settings(final int port) {
        return LendingSettings.of(port, targets);
    }

    @Override
    public List<String> start() throws IOException {
        return LendingSettings.start();
    }
}
