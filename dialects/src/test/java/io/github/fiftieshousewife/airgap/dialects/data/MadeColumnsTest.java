package io.github.fiftieshousewife.airgap.dialects.data;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import org.junit.jupiter.api.Test;

// A table's made columns, in H2 in PostgreSQL's mode: its keys, then its dates and times
class MadeColumnsTest {

    @Test
    void namesTheKeysThenTheDatesAndTimes() throws Exception {
        try (Connection connection = DriverManager.getConnection(
                "jdbc:h2:mem:made;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")) {
            final Database database = new DirectDatabase(connection);
            database.run("create table clients (id integer primary key, name varchar(9), born date,"
                    + " seen timestamp, paid numeric(9, 2))");
            assertThat(MadeColumns.of(database, "clients")).isEqualTo("id,born,seen");
        }
    }
}
