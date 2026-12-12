package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.GuardReader;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.GuardTrial;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.ConditionRows;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import java.io.File;
import java.net.URISyntaxException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// A try that failed on a member's check that it is active, the row its SQL found put in the state that passes it
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD", "PATH_TRAVERSAL_IN"},
        justification = "An H2 database in memory, made for the test; the test classes' own folder")
class GuardStatesTest {

    private static final String FIXTURE = "io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture.";

    private static Connection database() throws SQLException {
        return DriverManager.getConnection("jdbc:h2:mem:members;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "INIT=CREATE TABLE IF NOT EXISTS m_member (id INT PRIMARY KEY, status_enum INT)\\;"
                + "MERGE INTO m_member VALUES (2, 100)", "sa", "");
    }

    private static GuardStates states(final Connection connection) throws SQLException, URISyntaxException {
        final File classes = new File(GuardStatesTest.class.getProtectionDomain().getCodeSource().getLocation()
                .toURI());
        return GuardStates.builder().reader(new GuardReader(new ClassPathFiles(Collections.singletonList(classes))))
                .trial(new GuardTrial(GuardStatesTest.class.getClassLoader()))
                .rows(new ConditionRows(connection, Catalog.read(connection), LocalDate.of(2026, 12, 12))).build();
    }

    private static TryOutcome failedOnTheCheck() {
        final Lookup member = Lookup.builder().table("m_member").column("id").value("2").found(true)
                .conditions(LookupConditions.of("select id, status_enum from m_member where id = ?",
                        Collections.singletonMap(1, "2"), "2").orElseThrow(IllegalStateException::new)).build();
        return TryOutcome.builder().status(403).fault(new Fault("The member is not active",
                FIXTURE + "MemberNotActiveException", FIXTURE + "MemberValidator.validateChild:25")).read(member)
                .build();
    }

    private static int status(final Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT status_enum FROM m_member WHERE id = 2")) {
            rows.next();
            return rows.getInt(1);
        }
    }

    @Test
    void setsTheRowTheTryFoundToTheValueThatPassesTheCheckOnce() throws SQLException, URISyntaxException {
        try (Connection connection = database()) {
            final GuardStates states = states(connection);
            final boolean changed = states.test(failedOnTheCheck());
            final boolean again = states.test(failedOnTheCheck());
            final int status = status(connection);

            assertAll(
                    () -> assertThat(changed).isTrue(),
                    () -> assertThat(again).isFalse(),
                    () -> assertThat(status).isEqualTo(300));
        }
    }
}
