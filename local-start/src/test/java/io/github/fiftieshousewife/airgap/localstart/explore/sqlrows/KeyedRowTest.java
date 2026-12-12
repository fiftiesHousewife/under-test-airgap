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
import org.junit.jupiter.api.Test;

// A row made with SQL for a lookup by its key holds that key, and the database's identity goes on above it, so a row
// the application makes later doesn't take the same key
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD"},
        justification = "An H2 database in memory, made for the test")
class KeyedRowTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 12);

    @Test
    void makesTheRowWithTheKeyLookedUpAndKeepsTheIdentityAboveIt() throws SQLException {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:keyed;MODE=PostgreSQL;"
                + "DATABASE_TO_LOWER=TRUE;INIT=RUNSCRIPT FROM 'classpath:io/github/fiftieshousewife/airgap/localstart/"
                + "explore/sqlrows/sqlrows.sql'", "sa", "")) {
            final ConditionRows rows = new ConditionRows(connection, Catalog.read(connection), TODAY);
            final String keyed = rows.make(RowConditions.builder().table("m_client").lookedUpBy("id")
                    .own(Collections.singletonMap("id", "7")).build(), "id");
            final String next = rows.make(RowConditions.builder().table("m_client").build(), "id");

            assertAll(
                    () -> assertThat(keyed).isEqualTo("7"),
                    () -> assertThat(next).isEqualTo("8"));
        }
    }
}
