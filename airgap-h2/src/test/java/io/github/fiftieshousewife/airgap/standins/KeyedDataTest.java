package io.github.fiftieshousewife.airgap.standins;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A write to a table keeps the tables a foreign key ties to it, which the database checks with no statement naming
// them: a delete blocked by a row referring to the one deleted met that row, so a test of it must load it.
class KeyedDataTest {

    // The versions of messages kept, after a group with a message is made, the messages are read if asked, and the
    // group's delete is blocked
    private static List<String> messagesKept(final Path folder, final String database, final boolean readFirst)
            throws SQLException, IOException {
        TableDataTest.capturingInto(folder);
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:" + database);
                Statement statement = connection.createStatement()) {
            madeWithAMessage(statement);
            if (readFirst) {
                statement.execute("select * from messages");
            }
            try {
                statement.execute("delete from groups where id = 1");
            } catch (SQLException blocked) {
                statement.execute("select 1");
            }
        }
        return TableDataTest.logged(folder).stream().filter(line -> line.contains("\"table\":\"messages\""))
                .map(line -> line.split(database + "/messages@")[1].split("\"")[0]).collect(Collectors.toList());
    }

    private static void madeWithAMessage(final Statement statement) throws SQLException {
        statement.execute("create table groups (id integer primary key)");
        statement.execute("create table messages (id integer primary key, group_id integer references groups (id))");
        statement.execute("insert into groups values (1)");
        statement.execute("insert into messages values (1, 1)");
    }

    @Test
    void keepsATableAForeignKeyTiesToTheOneWritten(@TempDir final Path folder) throws SQLException, IOException {
        assertThat(messagesKept(folder, "groups_keyed", false)).containsExactly("", "1");
    }

    @Test
    void keepsATiedTableAgainForEachWriteThoughARequestBeforeKeptIt(@TempDir final Path folder)
            throws SQLException, IOException {
        assertThat(messagesKept(folder, "groups_kept", true)).containsExactly("", "1", "1");
    }
}
