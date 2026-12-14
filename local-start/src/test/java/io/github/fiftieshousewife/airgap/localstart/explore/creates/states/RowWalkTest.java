package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.states.Members.database;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowKeys;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.net.MalformedURLException;
import java.net.URI;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

// A command that fails before another moves the row, as a disbursal does before an approval, is sent again in the
// state the other leads to: a member in status 100 is approved to 200, then disbursed to 300
@SuppressFBWarnings(value = {"SQL_INJECTION_JDBC", "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE"},
        justification = "The SQL is the test's own, made with the dialects' Sql")
class RowWalkTest {

    @Test
    void sendsACommandThatFailedAgainOnceAnotherMovedTheRow() throws SQLException, MalformedURLException {
        try (Connection connection = database()) {
            final RowWalk walk = RowWalk.builder().table("m_walked").key("2").commands(commands())
                    .rows(new RowKeys(connection, Catalog.read(connection)))
                    .send((command, ignoredKey) -> sent(connection, command.getValue())).build();
            final boolean approved = walk.forward();
            final boolean disbursed = walk.forward();
            final boolean further = walk.forward();
            final int status = walked(connection);

            assertAll(
                    () -> assertThat(approved).isTrue(),
                    () -> assertThat(disbursed).isTrue(),
                    () -> assertThat(further).isFalse(),
                    () -> assertThat(status).isEqualTo(300));
        }
    }

    private static int walked(final Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(Sql.of("SELECT {} FROM {} WHERE {} = {}",
                        Sql.name("status_enum"), Sql.name("m_walked"), Sql.name("id"), Sql.number(2)).toString())) {
            rows.next();
            return rows.getInt(1);
        }
    }

    private static List<RowCommand> commands() throws MalformedURLException {
        final Operation operation = Operation.builder().method("POST")
                .url(URI.create("http://localhost/members/2").toURL()).build();
        final RowCommand disburse = RowCommand.builder().operation(operation).keyName("memberId").field("command")
                .value("disburse").build();
        return Arrays.asList(disburse, disburse.toBuilder().value("approve").build());
    }

    // 200 for a disbursal of an approved member or an approval of a new one, as the application's own rules would;
    // else 400, leaving the row as it was
    private static int sent(final Connection connection, final String command) {
        final int from = "disburse".equals(command) ? 200 : 100;
        final String status = "status_enum";
        try (Statement update = connection.createStatement()) {
            return update.executeUpdate(Sql.of("UPDATE {} SET {} = {} WHERE {} = {} AND {} = {}", Sql.name("m_walked"),
                    Sql.name(status), Sql.number(from + 100), Sql.name("id"), Sql.number(2), Sql.name(status),
                    Sql.number(from)).toString()) == 1 ? 200 : 400;
        } catch (SQLException failed) {
            return 500;
        }
    }
}
