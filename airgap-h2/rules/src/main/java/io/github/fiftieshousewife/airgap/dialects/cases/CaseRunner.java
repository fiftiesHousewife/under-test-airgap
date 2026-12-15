package io.github.fiftieshousewife.airgap.dialects.cases;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.jdbc.H2StandIns;
import io.github.fiftieshousewife.airgap.dialects.jdbc.Statements;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Checks a dialect's contract cases, each on a new H2 stand-in database in the dialect's mode, with its pack: the
 * case's statement, sent as the application would send it, becomes what the case says, runs, and leaves the database
 * answering the case's query as the case says. Run in a JVM of its own, with H2 on the class path, never by the agent,
 * since it names JDBC's types. As a program: the dialect, the folder of the project's rules or {@code -}, and the
 * folder of cases; it fails, naming each case that didn't hold.
 */
@SuppressFBWarnings(value = {"SQL_INJECTION_JDBC", "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE"},
        justification = "A project's own test statements, run on an H2 database in memory made for each case")
public final class CaseRunner {

    private static final AtomicInteger DATABASES = new AtomicInteger();

    private CaseRunner() {
    }

    /**
     * @param arguments the dialect, the project's rules folder or {@code -}, and the cases' folder
     * @throws IOException if a case or rule can't be read
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The project's own folders, from its build")
    public static void main(final String... arguments) throws IOException {
        final Dialect dialect = Dialect.named(arguments[0], "-".equals(arguments[1]) ? null : new File(arguments[1]));
        final List<String> failed = failures(dialect, new File(arguments[2]).toPath());
        if (!failed.isEmpty()) {
            throw new IllegalStateException("dialect cases that don't hold:\n  " + String.join("\n  ", failed));
        }
    }

    // Why each case in the folder doesn't hold, one line a case
    static List<String> failures(final Dialect dialect, final Path folder) throws IOException {
        final List<String> failed = new ArrayList<>();
        for (final Path file : cases(folder)) {
            final String failure = check(dialect, ContractCase.read(file));
            if (failure != null) {
                failed.add(failure);
            }
        }
        return failed;
    }

    static List<Path> cases(final Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            return Collections.emptyList();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file -> file.toString().endsWith(".case")).sorted().collect(Collectors.toList());
        }
    }

    /**
     * @param dialect the dialect's rules
     * @param contract the case, run on a new H2 database of its own
     * @return why the case doesn't hold, or null if it does
     */
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // any failure of a case is its result
    public static String check(final Dialect dialect, final ContractCase contract) {
        try (Connection standIn = (Connection) new H2StandIns(CaseRunner.class.getClassLoader(), dialect)
                .connect("case_" + DATABASES.incrementAndGet(), new Properties())) {
            run(standIn, contract.getGiven());
            final String becomes = becomes(new Statements(dialect, standIn), contract);
            return contract.becameAsSaid(becomes) ? gave(standIn, contract)
                    : contract.getName() + ": became " + becomes;
        } catch (Exception failed) {
            return contract.getName() + ": " + Objects.toString(failed.getMessage(), failed.toString());
        }
    }

    private static String gave(final Connection standIn, final ContractCase contract) throws SQLException {
        final List<String> answer = answer(standIn, contract);
        return contract.gaveAsSaid(answer) ? null : contract.getName() + ": gave " + answer;
    }

    private static String becomes(final Statements statements, final ContractCase contract) throws Exception {
        if (contract.getAfterError() != 0) {
            // As the stand-in does: the rules for every statement, then those for the error H2 gave
            return statements.afterError(contract.getAfterError(), statements.apply(contract.getRun()));
        }
        final String sql = statements.apply(contract.getRun());
        return sql == null ? ContractCase.SKIPPED : sql;
    }

    // Runs the case's statement, then its query; the first column of what the last of them answers, one value a row
    static List<String> answer(final Connection standIn, final ContractCase contract) throws SQLException {
        final List<String> all = new ArrayList<>();
        all.add(contract.getRun());
        all.addAll(contract.getThen());
        final List<String> values = new ArrayList<>();
        try (Statement statement = standIn.createStatement()) {
            for (final String sql : all) {
                if (statement.execute(sql)) {
                    values.clear();
                    read(statement.getResultSet(), values);
                }
            }
        }
        return values;
    }

    private static void read(final ResultSet rows, final List<String> values) throws SQLException {
        try (ResultSet each = rows) {
            while (each.next()) {
                values.add(each.getString(1));
            }
        }
    }

    static void run(final Connection standIn, final List<String> statements) throws SQLException {
        try (Statement statement = standIn.createStatement()) {
            for (final String sql : statements) {
                statement.execute(sql);
            }
        }
    }
}
