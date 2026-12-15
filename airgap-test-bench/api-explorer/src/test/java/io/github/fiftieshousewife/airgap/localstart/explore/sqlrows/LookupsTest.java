package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// A lookup over several tables that compares a column written without its table with the marker: the row's table is
// the one of them the schema gives that column
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD"},
        justification = "An H2 database in memory, made for the test")
class LookupsTest {

    private static final String LOOKUP = "select application_table_name from x_registered_table where exists("
            + "select 1 from m_appuser_role ur join m_role r on r.id = ur.role_id where ur.appuser_id = ? and"
            + " registered_table_name = ?)";

    @Test
    void findsTheTableOfAColumnWrittenWithoutItsTableInTheSchema() throws SQLException {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:lookups;MODE=PostgreSQL;"
                + "DATABASE_TO_LOWER=TRUE;INIT=RUNSCRIPT FROM 'classpath:io/github/fiftieshousewife/airgap/localstart/"
                + "explore/sqlrows/lookups.sql'", "sa", "")) {
            assertThat(new Lookups(Catalog.read(connection).tables()).of(LOOKUP, Collections.singletonMap(2,
                    "agx1yz"), "agx1yz").map(RowConditions::getTable)).contains("x_registered_table");
        }
    }
}
