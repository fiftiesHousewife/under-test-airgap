package io.github.fiftieshousewife.airgap.testbench.explore.lending;

import com.sun.net.httpserver.HttpExchange;
import io.github.fiftieshousewife.airgap.testbench.explore.TestApplications;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.savings.SavingsAccounts;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.security.TwoFactor;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.BodyValues;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.ThrownRecord;
import io.github.fiftieshousewife.airgap.testbench.servers.SuppressForbidden;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A small lending API for the explorer's tests, written as a real one behaves: its document at /v3/api-docs, and
// creates and reads that each stand for a kind of rule a real application has
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
public final class SmallLending implements TestApplications.Application {

    private static final Pattern LOAN = Pattern.compile("/api/loans/([^/]+)");
    private static final Pattern CHARGES = Pattern.compile("/api/loans/([^/]+)/charges");
    private static final Pattern CHARGE = Pattern.compile("/api/loans/([^/]+)/charges/([^/]+)");
    private static final Pattern SAVINGS = Pattern.compile("/api/savingsaccounts/([^/]+)");
    private final List<String> targets;
    private final LendingTables tables;
    private Lending lending;
    private LoanCharges charges;
    private Originators originators;
    private SavingsAccounts savings;
    private AnsweredCreates answered;
    private ThrownRecord thrown;
    private TwoFactor twoFactor;
    private boolean twoFactorOn;

    public SmallLending(final String... targets) {
        this.targets = Arrays.asList(targets);
        try {
            this.tables = new LendingTables();
        } catch (SQLException unmade) {
            throw new IllegalStateException(unmade);
        }
    }

    // With two-factor login on (see TwoFactor), as its setting turns it on
    public SmallLending withTwoFactor() {
        twoFactorOn = true;
        return this;
    }

    // Each top-level create it answered: the status, the path, the body and the response
    public List<String> served() {
        return answered == null ? Collections.emptyList() : answered.served();
    }

    // The rows a query of one of its tables finds, for a test to read what a run left
    public List<Map<String, Object>> rows(final String sql, final String table) throws SQLException {
        return tables.query(sql, table, List.of());
    }

    // Its tables' database in memory, which a test serves over H2's TCP server as the agent serves a stand-in's
    public String databaseName() {
        return tables.databaseName();
    }

    @Override
    public void answer(final HttpExchange exchange, final Path record) throws IOException {
        if (lending == null) {
            started(record);
        }
        final String path = exchange.getRequestURI().getPath();
        if ("/v3/api-docs".equals(path)) {
            TestApplications.respond(exchange, 200,
                    TestApplications.resource(SmallLending.class, "small-lending.json"));
            return;
        }
        final Optional<Response> stopped = twoFactor == null ? Optional.empty() : twoFactor.answer(path, exchange);
        final Response response = stopped.isPresent() ? stopped.get() : handled(exchange.getRequestMethod(), path,
                exchange);
        answered.ended(exchange);
        TestApplications.respond(exchange, response.getStatus(), response.getBody());
    }

    private void started(final Path record) {
        final LendingRecord lines = new LendingRecord(record);
        lending = new Lending(tables, lines);
        charges = new LoanCharges(lending, lines);
        originators = new Originators(lines);
        savings = new SavingsAccounts(tables, lines);
        thrown = new ThrownRecord(record);
        answered = new AnsweredCreates(thrown, lines.comparisons(), LendingCreates.of(tables, lending, lines));
        twoFactor = twoFactorOn ? new TwoFactor(tables, lines) : null;
    }

    private Response handled(final String method, final String path, final HttpExchange exchange) throws IOException {
        if ("POST".equals(method)) {
            return posted(path, exchange);
        }
        if ("GET".equals(method)) {
            return LendingReads.read(path, lending, charges);
        }
        final Matcher loan = LOAN.matcher(path);
        return "DELETE".equals(method) && loan.matches() ? lending.deleteLoan(loan) : Response.notFound();
    }

    private Response posted(final String path, final HttpExchange exchange) throws IOException {
        final Matcher charge = CHARGE.matcher(path);
        if ("/api/originators".equals(path)) {
            return originators.create(BodyValues.of(exchange));
        }
        if ("/api/scheduler".equals(path)) {
            return Scheduler.command(exchange.getRequestURI().getQuery());
        }
        final Matcher account = SAVINGS.matcher(path);
        if (account.matches()) {
            return savings.command(account.group(1), exchange, thrown);
        }
        return charge.matches() ? charges.command(charge, exchange.getRequestURI().getQuery())
                : created(path, exchange);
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
