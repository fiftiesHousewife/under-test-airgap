package io.github.fiftieshousewife.airgap.dialects.cases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * On a database standing for the real one, plain H2 here: a case it gives as said has no difference, one it gives
 * otherwise or rejects is named with what it gave or why, one that checks the stand-in only is left out, and what each
 * case made is cleared before the next.
 */
class RealDatabaseCasesTest {

    private static final String CLEARING = "DROP ALL OBJECTS";

    @TempDir
    Path folder;

    private Path write(final String name, final String text) throws IOException {
        return Files.write(folder.resolve(name), text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void namesEachCaseTheDatabaseGivesOtherwiseOrRejects() throws IOException, SQLException {
        final Path agrees = write("agrees.case", "-- given\nCREATE TABLE t (a INT)\n/\nINSERT INTO t VALUES (1)\n/\n"
                + "-- run\nSELECT a FROM t\n-- after error 1 becomes\nSELECT b FROM t\n-- gives\n1\n");
        final Path differs = write("differs.case", "-- run\nSELECT 2\n-- gives\n3\n");
        final Path rejected = write("rejected.case", "-- run\nNOT SQL AT ALL\n");
        final Path again = write("again.case", "-- given\nCREATE TABLE t (a INT)\n/\n-- run\nSELECT COUNT(*) FROM t\n"
                + "-- gives\n0\n");
        try (Connection real = DriverManager.getConnection("jdbc:h2:mem:real_database_cases")) {
            final String first = RealDatabaseCases.differenceOn(real, agrees, CLEARING);
            final String second = RealDatabaseCases.differenceOn(real, differs, CLEARING);
            final String third = RealDatabaseCases.differenceOn(real, rejected, CLEARING);
            final String fourth = RealDatabaseCases.differenceOn(real, again, CLEARING);
            assertAll(
                    () -> assertThat(first).isNull(),
                    () -> assertThat(second).isEqualTo("differs: gives [2] where the stand-in gives [3]"),
                    () -> assertThat(third).startsWith("rejected: rejected it, Syntax error"),
                    () -> assertThat(fourth).as("the table the first case made was cleared").isNull());
        }
    }

    @Test
    void leavesOutACaseThatChecksTheStandInOnly() throws IOException, SQLException {
        final Path standInOnly = write("installation.case", "-- stand-in only\nCounts what an installation made.\n"
                + "-- run\nSELECT 2\n-- gives\n3\n");
        try (Connection real = DriverManager.getConnection("jdbc:h2:mem:real_database_stand_in_only")) {
            assertThat(RealDatabaseCases.differenceOn(real, standInOnly, CLEARING)).isNull();
        }
    }
}
