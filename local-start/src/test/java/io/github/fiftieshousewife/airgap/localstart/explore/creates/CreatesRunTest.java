package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.ConditionRows;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

// A lookup of a table the stand-in's schema lacks, as one in another schema, isn't read as finding no row, which would
// make a row with SQL
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD"},
        justification = "An H2 database in memory, made for the test")
class CreatesRunTest {

    @Test
    void endsALookupWhoseQueryFailedRatherThanReadingItAsNoRow() throws SQLException {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:unread", "sa", "")) {
            final ConditionRows rows = new ConditionRows(connection, Catalog.read(connection), LocalDate.of(2026, 12,
                    12));
            final Lookup lookup = Lookup.builder().table("m_tenant").column("id").value("1000003").referred(true)
                    .conditions(RowConditions.builder().table("m_tenant").lookedUpBy("id").build()).build();

            assertThatThrownBy(() -> CreatesRun.found(rows, lookup)).isInstanceOf(RowsUnread.class);
        }
    }
}
