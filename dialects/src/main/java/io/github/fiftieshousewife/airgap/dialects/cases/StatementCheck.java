package io.github.fiftieshousewife.airgap.dialects.cases;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.Refusals;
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
import java.util.List;
import java.util.Properties;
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
 * procedures' stubs file, makes a call a stub answers {@code stubbed}, a tab and the procedure, never given to H2;
 * H2's message for a call with no stub names the procedure as needing one.
 */
@SuppressFBWarnings(value = {"SQL_INJECTION_JDBC",
    "SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING", "PATH_TRAVERSAL_IN"},
        justification = "The application's own recorded statements, on an H2 database in memory made for the check;"
                + " the loop's own files and the project's rules")
public final class StatementCheck {

    private static final Pattern CHANGES_SCHEMA = Pattern.compile("(?i)^\\s*(?:CREATE\\s+(?:TABLE|(?:UNIQUE\\s+)?INDEX"
            + "|SEQUENCE|SCHEMA|VIEW)|ALTER\\s+TABLE|DROP\\s+(?:TABLE|INDEX|SEQUENCE|VIEW))\\b");
    private static final Pattern SPACES = Pattern.compile("\\s+");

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
                .connect("statement_check_" + dialect.getName(), new Properties())) {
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
        final CallText call = CallText.of(sql);
        if (call != null && stubs.of(call.getProcedure()) != null) {
            return "stubbed\t" + call.getProcedure();
        }
        return call == null ? judged(standIn, sql) : unstubbed(call, judged(standIn, sql));
    }

    // What H2 said of a call to a procedure with no stub, naming it as needing one
    private static String unstubbed(final CallText call, final String said) {
        final int tab = said.indexOf('\t');
        return said.startsWith("0\t") ? said : said.substring(0, tab + 1) + "no stub for " + call.getProcedure()
                + " in testing/airgap-procedures/: " + said.substring(tab + 1);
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
