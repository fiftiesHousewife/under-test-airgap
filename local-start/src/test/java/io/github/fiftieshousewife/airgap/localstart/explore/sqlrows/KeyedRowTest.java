package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Set;
import org.junit.jupiter.api.Test;

// A row made with SQL takes the key the database generates, far below the markers a field is sent, and goes only to
// the field it was made for: a find for another field's lookup by the same conditions leaves it out
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD"},
        justification = "An H2 database in memory, made for the test")
class KeyedRowTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 12);
    private static final long FIRST_MARKER = 1_000_003L;

    private static Connection connection(final String name) throws SQLException {
        return DriverManager.getConnection("jdbc:h2:mem:" + name + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "INIT=RUNSCRIPT FROM 'classpath:io/github/fiftieshousewife/airgap/localstart/explore/sqlrows/"
                + "sqlrows.sql'", "sa", "");
    }

    @Test
    void makesTheRowWithAKeyTheDatabaseGenerates() throws SQLException {
        try (Connection connection = connection("generated")) {
            final ConditionRows rows = new ConditionRows(connection, Catalog.read(connection), TODAY);
            final String first = rows.make(RowConditions.builder().table("m_client").lookedUpBy("id").build(), "id");
            final String second = rows.make(RowConditions.builder().table("m_client").lookedUpBy("id").build(), "id");

            assertAll(
                    () -> assertThat(Long.parseLong(first)).isLessThan(FIRST_MARKER),
                    () -> assertThat(Long.parseLong(second)).isEqualTo(Long.parseLong(first) + 1));
        }
    }

    @Test
    void leavesTheRowsItMadeOutOfAFind() throws SQLException {
        try (Connection connection = connection("left-out")) {
            final ConditionRows rows = new ConditionRows(connection, Catalog.read(connection), TODAY);
            final RowConditions headOffice = RowConditions.builder().table("m_client").lookedUpBy("id")
                    .own(Collections.singletonMap("short_name", "hq")).build();
            rows.make(headOffice, "id");

            assertThat(rows.find(headOffice, "id")).isEmpty();
        }
    }

    // The only code value is the client type Corporate, and a code and its value are unique together
    @Test
    void makesARowWhoseUniqueKeyOfSeveralColumnsDiffersFromTheRowItWasCopiedFrom() throws SQLException {
        try (Connection connection = connection("compositeKey")) {
            final String made = new ConditionRows(connection, Catalog.read(connection), TODAY).make(RowConditions
                    .builder().table("m_code_value").lookedUpBy("id").own(Collections.singletonMap("code_id", "2"))
                    .build(), "id");

            assertThat(made).isNotEmpty();
        }
    }

    // Two client rows, made by two finds' tables: a find avoiding the first's id, as another field sends it, finds the
    // second, and one avoiding both finds none
    @Test
    void findsARowWhoseIdNoOtherFieldSends() throws SQLException {
        try (Connection connection = connection("avoided")) {
            final RowConditions client = RowConditions.builder().table("m_client").lookedUpBy("id").build();
            final String first = new ConditionRows(connection, Catalog.read(connection), TODAY).make(client, "id");
            final String second = new ConditionRows(connection, Catalog.read(connection), TODAY).make(client, "id");
            final ConditionRows rows = new ConditionRows(connection, Catalog.read(connection), TODAY);

            assertAll(
                    () -> assertThat(rows.find(client.toBuilder().avoided(Set.of(first)).build(), "id"))
                            .contains(second),
                    () -> assertThat(rows.find(client.toBuilder().avoided(Set.of(first, second)).build(), "id"))
                            .isEmpty());
        }
    }
}
