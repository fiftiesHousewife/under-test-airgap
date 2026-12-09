package io.github.fiftieshousewife.airgap.dialects.cases;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.Refusals;
import io.github.fiftieshousewife.airgap.dialects.calls.CallBlock;
import io.github.fiftieshousewife.airgap.dialects.calls.CallText;
import io.github.fiftieshousewife.airgap.dialects.calls.Stubs;
import io.github.fiftieshousewife.airgap.dialects.jdbc.H2StandIns;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/**
 * Checks each statement an application was recorded sending against a database's schema, on a new H2 stand-in in
 * the dialect's mode, with its pack and the schema, each statement passing through the dialect's rules as the
 * application's would: one that makes, changes or drops a table, index, sequence, schema or view (as an application
 * making its own tables sends) is run, in the order given; every other is prepared and never run, so nothing is read
 * or written, and nothing an application can't send to a database (H2's linked tables, Java aliases) runs. Run in a
 * JVM of its own, with this module and H2 on its class path: every statement it is given ran first, under the agent, in
 * the start that sent it. As a program: the dialect, the project's rules folder or {@code -}, the schema file or
 * {@code -}, the file of statements (one a line: its id, a tab, its SQL), and the file to write: H2's version on the
 * first line, then one line a statement: its id, a tab, H2's error code (0 if it compiled), a tab, H2's message on
 * one line; or, for a statement the stand-in skipped rather than gave H2, its id, a tab, {@code skipped}, a tab, and
 * why, as the rules told it, so a skip is never counted as compiling. An optional sixth argument, the system's
 * procedures' stubs file, makes a call a stub answers {@code stubbed}, a tab and the procedure; a call with no stub is
 * rejected with H2's code for a function not found, naming the procedure as needing one. Neither is given to H2,
 * since the stand-in answers every call to a procedure itself.
 */
@SuppressFBWarnings(value = {"SQL_INJECTION_JDBC",
    "SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING", "PATH_TRAVERSAL_IN"},
        justification = "The application's own recorded statements, on an H2 database in memory made for the check;"
                + " the loop's own files and the project's rules")
public final class StatementCheck {

    private static final Pattern CHANGES_SCHEMA = Pattern.compile("(?i)^\\s*(?:CREATE\\s+(?:TABLE|(?:UNIQUE\\s+)?INDEX"
            + "|SEQUENCE|SCHEMA|VIEW)|ALTER\\s+TABLE|DROP\\s+(?:TABLE|INDEX|SEQUENCE|VIEW))\\b");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final int NO_SUCH_FUNCTION = 90_022;
    private static final AtomicInteger CHECKS = new AtomicInteger();

    private StatementCheck() {
    }

    /**
     * @param arguments the dialect, the rules folder or {@code -}, the schema or {@code -}, the statements, the output
     * @throws Exception if a file can't be read or written, or H2 can't be loaded
     */
    public static void main(final String... arguments) throws Exception {
        final Dialect dialect = Dialect.named(arguments[0], file(arguments[1])).withSchema(file(arguments[2]))
                .withStubs(file(arguments.length > 5 ? arguments[5] : "-"));
        final ClassLoader loader = ClassLoader.getSystemClassLoader();
        final List<String> checked = new ArrayList<>();
        checked.add(String.valueOf(Class.forName("org.h2.Driver", false, loader).getPackage()
                .getImplementationVersion()));
        final CheckSkips skipped = new CheckSkips();
        try (Connection standIn = (Connection) new H2StandIns(loader, dialect).recordingTo(skipped)
                .connect("statement_check_" + dialect.getName() + "_" + CHECKS.incrementAndGet(), new Properties())) {
            for (final String line : Files.readAllLines(Paths.get(arguments[3]), StandardCharsets.UTF_8)) {
                final String[] idAndSql = line.split("\t", 2);
                skipped.forget();
                checked.add(idAndSql[0] + "\t" + skipped.or(check(standIn, idAndSql.length > 1 ? idAndSql[1] : "",
                        dialect.getStubs())));
            }
        }
        Files.write(Paths.get(arguments[4]), checked, StandardCharsets.UTF_8);
    }

    private static File file(final String argument) {
        return "-".equals(argument) ? null : new File(argument);
    }

    // H2's code and message: 0 and nothing if it compiled; -1 and why for a statement the stand-in refuses to run;
    // stubbed and the procedure for a call a stub answers, which H2 never judges
    static String check(final Connection standIn, final String sql, final Stubs stubs) {
        final String refused = Refusals.anywhere(sql);
        if (refused != null) {
            return "-1\trefused by the stand-in: " + refused;
        }
        final List<CallText> calls = callsIn(sql);
        if (calls.isEmpty()) {
            return judged(standIn, sql);
        }
        return calls.stream().filter(each -> stubs.of(each.getProcedure()) == null).findFirst()
                .map(each -> NO_SUCH_FUNCTION + "\tno stub for " + each.getProcedure()
                        + " in testing/airgap-procedures/")
                .orElse("stubbed\t" + calls.get(0).getProcedure());
    }

    // The calls to procedures the SQL makes: one call, or each of an Oracle block of several; none for other SQL
    private static List<CallText> callsIn(final String sql) {
        final CallText call = CallText.of(sql);
        if (call != null) {
            return Collections.singletonList(call);
        }
        final CallBlock block = CallBlock.of(sql);
        return block == null ? Collections.emptyList() : block.getCalls();
    }

    private static String judged(final Connection standIn, final String sql) {
        try {
            if (CHANGES_SCHEMA.matcher(sql).find()) {
                run(standIn, sql);
            } else {
                prepare(standIn, sql);
            }
            return "0\t";
        } catch (SQLException rejected) {
            return rejected.getErrorCode() + "\t" + oneLine(rejected.getMessage());
        }
    }

    private static void run(final Connection standIn, final String sql) throws SQLException {
        try (Statement statement = standIn.createStatement()) {
            statement.execute(sql);
        }
    }

    // Asking for the parameters makes the driver check the statement, as some drivers check nothing at prepare
    @SuppressWarnings("PMD.GetterCallDoesNothing")
    private static void prepare(final Connection standIn, final String sql) throws SQLException {
        try (PreparedStatement statement = standIn.prepareStatement(sql)) {
            statement.getParameterMetaData();
        }
    }

    // H2's message without the statement it quotes, on one line
    static String oneLine(final String message) {
        final String text = message == null ? "" : message;
        final int quoted = text.indexOf("; SQL statement:");
        return SPACES.matcher(quoted < 0 ? text : text.substring(0, quoted)).replaceAll(" ").trim();
    }
}
