package io.github.fiftieshousewife.airgap.dialects.data;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The rows a request changed in one table, in H2 in PostgreSQL's mode: an insert with every column but those made, an
// update with only the columns it changed, a delete with the row it removed, and an update of made columns alone left
// out
class RowChangesTest {

    @Test
    void holdsEachInsertUpdateAndDeleteWithoutTheMadeColumns() throws Exception {
        try (Connection connection = DriverManager.getConnection(
                "jdbc:h2:mem:changes;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")) {
            final Database database = new DirectDatabase(connection);
            database.run(Sql.of("create table rates (id integer primary key, name varchar(9), percentage numeric(9, 2),"
                    + " seen timestamp)"));
            database.run(Sql.of("insert into rates values (1, 'kept', 1.50, null), (2, 'old', 2.00, null),"
                    + " (3, 'gone', 3.00, null), (4, 'seen', 4.00, null)"));
            final RowChanges changes = new RowChanges(database, "rates");
            changes.kept();
            database.run(Sql.of("insert into rates values (5, 'new', 5.25, current_timestamp)"));
            database.run(Sql.of("update rates set name = 'renamed' where id = 2"));
            database.run(Sql.of("update rates set seen = current_timestamp where id = 4"));
            database.run(Sql.of("delete from rates where id = 3"));
            assertThat(changes.changes()).containsExactlyInAnyOrder(
                    change(RowChanges.INSERTED, "name", "new", "percentage", "5.25"),
                    change(RowChanges.UPDATED, "name", "renamed"),
                    change(RowChanges.DELETED, "name", "gone", "percentage", "3.00"));
        }
    }

    private static Map<String, String> change(final String kind, final String... columns) {
        final Map<String, String> change = new LinkedHashMap<>();
        change.put(RowChanges.KIND, kind);
        for (int at = 0; at < columns.length; at += 2) {
            change.put(columns[at], columns[at + 1]);
        }
        return change;
    }
}
