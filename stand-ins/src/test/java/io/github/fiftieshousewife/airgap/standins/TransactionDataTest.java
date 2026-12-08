package io.github.fiftieshousewife.airgap.standins;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A table written in a transaction isn't kept again until the transaction ends: the stand-in keeps a table's state
// through a connection of its own, which sees the transaction's writes only once they are committed, so a read inside
// it would keep the rows as they were before. Once committed, or rolled back, by the JDBC call or as SQL, the next
// statement naming the table keeps it.
class TransactionDataTest {

    private static final String CLIENTS = "\"data\":\"clients_in_a_transaction/clients@";

    private static String[] statesAfter(final Path folder, final boolean rolledBackAsSql)
            throws SQLException, IOException {
        TableDataTest.capturingInto(folder);
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:oracle:clients_in_a_transaction");
                Statement statement = connection.createStatement()) {
            statement.execute("drop table if exists clients");
            statement.execute("create table clients (id integer primary key, name varchar(9))");
            statement.execute("insert into clients values (1, 'Ann'), (2, 'Bo')");
            connection.setAutoCommit(false);
            statement.execute("delete from clients where id = 2");
            TableDataTest.readTwice(statement);
            if (rolledBackAsSql) {
                statement.execute("ROLLBACK");
            } else {
                connection.commit();
            }
            TableDataTest.readTwice(statement);
        }
        return TableDataTest.logged(folder).stream().filter(line -> line.contains(CLIENTS))
                .map(line -> line.split(CLIENTS)[1].split("\"")[0]).toArray(String[]::new);
    }

    @Test
    void keepsATableWrittenInATransactionOnlyOnceItIsCommitted(@TempDir final Path folder)
            throws SQLException, IOException {
        assertThat(statesAfter(folder, false)).containsExactly("", "1-2", "1");
    }

    @Test
    void keepsItOnceARollbackSentAsSqlEndsTheTransaction(@TempDir final Path folder)
            throws SQLException, IOException {
        assertThat(statesAfter(folder, true)).containsExactly("", "1-2", "1-2");
    }
}
