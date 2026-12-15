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
import java.util.Optional;
import org.junit.jupiter.api.Test;

// A row of an empty table filled with the value a column needs, as an enum's name, where the fillers have one
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD"},
        justification = "An H2 database in memory, made for the test")
class FillersTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 12);

    @Test
    void fillsAColumnWithTheValueItNeedsAndTheRestByTheirTypes() throws SQLException {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:fillers;MODE=PostgreSQL;"
                + "DATABASE_TO_LOWER=TRUE;INIT=RUNSCRIPT FROM 'classpath:io/github/fiftieshousewife/airgap/"
                + "localstart/explore/sqlrows/sqlrows.sql'", "sa", "")) {
            final ConditionRows rows = new ConditionRows(connection, Catalog.read(connection), new Fillers(TODAY,
                    (table, column) -> "m_client".equals(table) && "short_name".equals(column)
                            ? Optional.of("ACTV") : Optional.empty()));
            final String made = rows.make(RowConditions.builder().table("m_client").build(), "id");
            final RowConditions client = RowConditions.builder().table("m_client")
                    .own(Collections.singletonMap("id", made)).build();

            assertAll(
                    () -> assertThat(rows.find(client, "short_name")).contains("ACTV"),
                    () -> assertThat(rows.find(client, "account_no")).contains("a1"),
                    () -> assertThat(rows.find(client, "office_id")).contains("1"));
        }
    }

    @Test
    void fillsByTypeAloneWhenMadeFromTheRunsDate() {
        assertThat(Fillers.of(TODAY).getColumns().valueFor("m_client", "short_name")).isEmpty();
    }
}
