package io.github.fiftieshousewife.airgap.dialects.cases;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Runs a dialect's contract cases on a real database, to see whether it gives what each case says the stand-in gives.
 * The rules play no part: each statement goes as the case writes it, as the application sends it. Run in a JVM of its
 * own, never by the agent, since it names JDBC's types.
 */
@SuppressFBWarnings(value = "SQL_INJECTION_JDBC",
        justification = "The statement that clears a case's objects, given by the comparison's own code")
public final class RealDatabaseCases {

    private RealDatabaseCases() {
    }

    /**
     * @param real a connection to the real database
     * @param file the case
     * @param clearing a statement that removes what the case made, run after it whatever happened
     * @return how the real database differs from what the case says, as one line, or null if it gives the same or
     *     the case checks the stand-in only
     * @throws IOException if the case can't be read
     * @throws SQLException if what the case made can't be cleared
     */
    public static String differenceOn(final Connection real, final Path file, final String clearing)
            throws IOException, SQLException {
        final ContractCase contract = ContractCase.read(file);
        if (contract.isStandInOnly()) {
            return null;
        }
        try {
            return difference(real, contract);
        } finally {
            try (Statement statement = real.createStatement()) {
                statement.execute(clearing);
            }
        }
    }

    private static String difference(final Connection real, final ContractCase contract) {
        try {
            CaseRunner.run(real, contract.getGiven());
            final List<String> answer = CaseRunner.answer(real, contract);
            return contract.gaveAsSaid(answer) ? null
                    : contract.getName() + ": gives " + answer + " where the stand-in gives " + contract.getGives();
        } catch (SQLException rejected) {
            return contract.getName() + ": rejected it, " + String.valueOf(rejected.getMessage()).split("\n")[0].trim();
        }
    }
}
