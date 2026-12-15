package io.github.fiftieshousewife.airgap.dialects.data;

import static io.github.fiftieshousewife.airgap.dialects.written.Row.deleted;
import static io.github.fiftieshousewife.airgap.dialects.written.Row.inserted;
import static io.github.fiftieshousewife.airgap.dialects.written.Row.updated;
import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// The rows a statement changed in a table of four rates, in H2 in PostgreSQL's mode
class RowChangesTest {

    private Connection connection;
    private Database database;
    private RowChanges rates;

    @BeforeEach
    void keepFourRates() throws Exception {
        connection = DriverManager.getConnection("jdbc:h2:mem:changes;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE");
        database = new DirectDatabase(connection);
        run("RUNSCRIPT FROM 'classpath:io/github/fiftieshousewife/airgap/dialects/data/four-rates.sql'");
        rates = new RowChanges(database, "rates");
        rates.keep();
    }

    @AfterEach
    void close() throws SQLException {
        connection.close();
    }

    @Test
    void anInsertedRowHoldsEveryColumn() throws Exception {
        run("INSERT INTO rates VALUES (5, 'new', 5.25, TIMESTAMP '2026-01-02 03:04:05')");
        assertThat(rates.changedSinceKept()).containsExactly(inserted()
                .with("id", "5").with("name", "new").with("percentage", "5.25").with("seen", "2026-01-02 03:04:05"));
    }

    @Test
    void anUpdatedRowHoldsOnlyTheColumnsItChanged() throws Exception {
        run("UPDATE rates SET name = 'renamed' WHERE id = 2");
        assertThat(rates.changedSinceKept()).containsExactly(updated().with("name", "renamed"));
    }

    @Test
    void aDeletedRowHoldsEveryColumn() throws Exception {
        run("DELETE FROM rates WHERE id = 3");
        assertThat(rates.changedSinceKept()).containsExactly(deleted()
                .with("id", "3").with("name", "gone").with("percentage", "3.00").with("seen", null));
    }

    @Test
    void anUpdateOfADateAloneIsLeftOut() throws Exception {
        run("UPDATE rates SET seen = CURRENT_TIMESTAMP WHERE id = 4");
        assertThat(rates.changedSinceKept()).isEmpty();
    }

    private void run(final String sql) throws Exception {
        database.run(Sql.of(sql));
    }
}
