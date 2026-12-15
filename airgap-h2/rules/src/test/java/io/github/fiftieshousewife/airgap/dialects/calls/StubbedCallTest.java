package io.github.fiftieshousewife.airgap.dialects.calls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.jdbc.H2StandIns;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A call in JDBC's escape form to a procedure with a stub is answered by the stand-in from the stub's first case whose
// values the call's in parameters match, set by position, by name or written in the call: its rows, made by H2 with
// each column's H2 type, read through the result set and getMoreResults in turn, each closed as the next is read, or
// its error, with the database's own code. A call no case answers fails, naming the procedure, and a call to a
// procedure with no stub is answered, so its setters are seen, and fails when run, naming the stub it needs.
class StubbedCallTest {

    private static final String STUBS = String.join("\n", "procedure\tbilling.invoice_lines",
            "parameter\tcustomer_id\tin", "parameter\tstatus\tin",
            "case", "when\tcustomer_id\t1", "when\tstatus\topen",
            "rows\tline_no\tinteger\tamount\tnumeric(10%2C+2)\tnote\tvarchar(20)",
            "row\t1\t12.5\tit%27s+paid", "row\t2\t3\t\\N",
            "rows\ttotal\tnumeric(10%2C+2)", "row\t15.5",
            "case", "when\tcustomer_id\t99", "error\t20001\tORA-20001%3A+no+such+customer");

    private static Connection standIn(final Path folder) throws Exception {
        final Path stubs = Files.write(folder.resolve("stubs-billing.txt"), STUBS.getBytes(StandardCharsets.UTF_8));
        return (Connection) new H2StandIns(StubbedCallTest.class.getClassLoader(),
                Dialect.named("oracle", null).withStubs(stubs.toFile())).connect("stubbed", new Properties());
    }

    @Test
    void answersACallWithItsCasesRowsMadeByH2(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder);
                CallableStatement call = connection.prepareCall("{call BILLING.invoice_lines(?, 'open')}")) {
            call.setInt(1, 1);
            final boolean rows = call.execute();
            final ResultSet lines = call.getResultSet();
            lines.next();
            final Object[] first = {lines.getInt("LINE_NO"), lines.getString("note")};
            final BigDecimal amount = lines.getBigDecimal("amount");
            lines.next();
            assertAll(
                    () -> assertThat(rows).isTrue(),
                    () -> assertThat(first).containsExactly(1, "it's paid"),
                    () -> assertThat(amount).isEqualByComparingTo("12.5"),
                    () -> assertThat(lines.getString("note")).isNull(),
                    () -> assertThat(lines.getStatement()).isSameAs(call),
                    () -> assertThat(call.getConnection()).isSameAs(connection));
        }
    }

    @Test
    void readsACasesAnswersInTurn(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder);
                CallableStatement call = connection.prepareCall("{call billing.invoice_lines(?, ?)}")) {
            call.setLong(1, 1L);
            call.setString(2, "open");
            final ResultSet lines = call.executeQuery();
            final boolean more = call.getMoreResults();
            final ResultSet total = call.getResultSet();
            total.next();
            assertAll(
                    () -> assertThat(lines.isClosed()).isTrue(),
                    () -> assertThat(more).isTrue(),
                    () -> assertThat(total.getBigDecimal(1)).isEqualByComparingTo("15.5"),
                    () -> assertThat(call.getMoreResults()).isFalse(),
                    () -> assertThat(call.getResultSet()).isNull());
        }
    }

    @Test
    void throwsACasesErrorAndFailsACallNoCaseAnswers(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder);
                CallableStatement call = connection.prepareCall("{ call billing.invoice_lines(?, ?) }")) {
            call.setString("customer_id", "99");
            call.setString("status", "open");
            assertAll(
                    () -> assertThatThrownBy(call::executeQuery).isInstanceOf(SQLException.class)
                            .hasMessage("ORA-20001: no such customer")
                            .matches(thrown -> ((SQLException) thrown).getErrorCode() == 20001),
                    () -> {
                        call.setString("customer_id", "7");
                        assertThatThrownBy(call::execute).isInstanceOf(SQLException.class)
                                .hasMessageContaining("no case of the stub for billing.invoice_lines");
                    });
        }
    }

    @Test
    void answersACallToAProcedureWithNoStubAndFailsItWhenRunNamingTheStubItNeeds(@TempDir final Path folder)
            throws Exception {
        try (Connection connection = standIn(folder);
             CallableStatement call = connection.prepareCall("{call billing.unknown(?)}")) {
            call.setInt(1, 7);
            assertThatThrownBy(call::execute).isInstanceOf(SQLException.class)
                    .hasMessageContaining("no stub for billing.unknown in testing/airgap-procedures/");
        }
    }

    @Test
    void readsNoStubsFromAFileThatIsntThere(@TempDir final Path folder) throws IOException {
        assertThat(Dialect.named("oracle", null).withStubs(folder.resolve("none.txt").toFile()).getStubs().isEmpty())
                .isTrue();
    }

    @Test
    void refusesAColumnThatIsNoPlainNameOrType(@TempDir final Path folder) throws IOException {
        final Path bad = Files.write(folder.resolve("bad.txt"), Arrays.asList("procedure\tp", "case",
                "rows\tx\tinteger%29%3B+DROP+TABLE+t"), StandardCharsets.UTF_8);
        assertThatThrownBy(() -> Stubs.read(Files.readAllLines(bad), bad.toString())).isInstanceOf(IOException.class)
                .hasMessageContaining("not a line of procedure stubs");
    }
}
