package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Catalog;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities.EntityColumns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities.EntityColumns.Column;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD"},
        justification = "An in-memory H2 with its own user")
class CatalogColumnsTest {

    private static final String URL = "jdbc:h2:mem:notes;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;INIT=RUNSCRIPT FROM "
            + "'classpath:io/github/fiftieshousewife/airgap/testbench/explore/paths/walk/rules/notes.sql'";

    @Test
    @DisplayName("A text column at H2's largest length, as the real database's text type becomes, has no length rule")
    void aTextColumnAtTheLargestLengthHasNone() throws SQLException {
        final EntityColumns note = new EntityColumns("example/Note", "m_note",
                Arrays.asList(mapped("note"), mapped("title")), Collections.emptyList());
        try (Connection connection = DriverManager.getConnection(URL, "sa", "")) {
            assertThat(CatalogColumns.of(note, Catalog.read(connection)).getColumns())
                    .extracting(Column::getColumn, Column::getLength)
                    .containsExactly(tuple("note", 0), tuple("title", 50));
        }
    }

    private static Column mapped(final String name) {
        return Column.builder()
                .field(name)
                .column(name)
                .nullable(true)
                .build();
    }
}
