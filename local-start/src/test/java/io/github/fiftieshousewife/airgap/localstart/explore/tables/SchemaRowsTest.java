package io.github.fiftieshousewife.airgap.localstart.explore.tables;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Locale;
import org.h2.Driver;
import org.h2.tools.Server;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The explorer reaches each database standing in through the server the agent lists, with the H2 from the jar the
// line holds, and shows its schema on the console. A server like the agent's serves a database under a key.
@Tag("no-sandbox")
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD", "PATH_TRAVERSAL_IN"},
        justification = "An in-memory H2 with its own user, and the test's own folder")
class SchemaRowsTest {

    private static final String DATABASE = "jdbc:h2:mem:rows;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;"
            + "INIT=RUNSCRIPT FROM 'classpath:io/github/fiftieshousewife/airgap/localstart/explore/tables/catalog.sql'";

    @Test
    void showsEachServedDatabasesTablesKeysAndLevels(@TempDir final Path folder) throws SQLException, IOException {
        DriverManager.getConnection(DATABASE, "sa", "").close();
        final Server server = Server.createTcpServer("-tcpPort", "0", "-tcpDaemon", "-ifExists", "-key", "airgapkey",
                "mem:rows").start();
        final String jar = new File(Driver.class.getProtectionDomain().getCodeSource().getLocation().getPath())
                .getPath();
        Files.write(folder.resolve("calls-h2-servers.jsonl"), Collections.singletonList(String.format(Locale.ROOT,
                "{\"database\":\"%s\",\"url\":\"jdbc:h2:tcp://localhost:%d/airgapkey\",\"user\":\"sa\","
                        + "\"h2_jar\":\"%s\"}", "jdbc:h2:mem:rows;MODE=PostgreSQL", server.getPort(), jar)),
                StandardCharsets.UTF_8);
        try {
            assertThat(SchemaRows.of(folder.resolve("calls-sql.jsonl").toFile()))
                    .containsExactly("schema of rows: 3 tables, 2 foreign keys, 2 levels");
        } finally {
            server.stop();
        }
    }

    @Test
    void showsNoRowWhereTheAgentServedNoDatabase(@TempDir final Path folder) throws IOException {
        assertAll(
                () -> assertThat(SchemaRows.of(folder.resolve("calls-sql.jsonl").toFile())).isEmpty(),
                () -> assertThat(SchemaRows.nameOf("jdbc:h2:mem:orders;MODE=Oracle")).isEqualTo("orders"));
    }
}
