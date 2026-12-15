package io.github.fiftieshousewife.airgap.standins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AirgapDriverTest {

    private static Path schema(final Path folder) throws IOException {
        final Path file = folder.resolve("orders.sql");
        Files.write(file, ("create table orders (id integer primary key, paid boolean);\n"
                + "insert into orders values (1, true);\n").getBytes(StandardCharsets.UTF_8));
        return file;
    }

    @Test
    void opensTheDatabaseInItsDialectWithItsSchemaAndRules(@TempDir final Path folder)
            throws IOException, SQLException {
        try (Connection connection = DriverManager.getConnection("jdbc:airgap:postgresql:orders_rules;schema="
                + schema(folder));
                Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE orders RENAME paid TO settled");
            try (ResultSet settled = statement.executeQuery("select count(*) from orders where settled = 'true'")) {
                settled.next();
                assertAll(
                        () -> assertThat(settled.getInt(1)).isEqualTo(1),
                        () -> assertThat(connection.getMetaData().getDatabaseProductName()).isEqualTo("PostgreSQL"));
            }
        }
    }

    @Test
    void runsTheSchemaOnceForEachDatabase(@TempDir final Path folder) throws IOException, SQLException {
        final String url = "jdbc:airgap:postgresql:orders_once;schema=" + schema(folder);
        try (Connection first = DriverManager.getConnection(url);
                Connection second = DriverManager.getConnection(url);
                Statement statement = second.createStatement();
                ResultSet rows = statement.executeQuery("select count(*) from orders")) {
            rows.next();
            assertAll(
                    () -> assertThat(rows.getInt(1)).isEqualTo(1),
                    () -> assertThat(first.isValid(1)).isTrue());
        }
    }

    @Test
    void answersCallsFromStubsOnTheClassPath() throws SQLException {
        try (Connection connection = DriverManager.getConnection(
                "jdbc:airgap:postgresql:billing;stubs=classpath:airgap/billing/stubs.txt");
                CallableStatement call = connection.prepareCall("{call total()}")) {
            call.execute();
            final ResultSet total = call.getResultSet();
            total.next();
            assertThat(total.getInt("total")).isEqualTo(15);
        }
    }

    @Test
    void leavesOtherUrlsToTheirDrivers() throws SQLException {
        assertThat(new AirgapDriver().connect("jdbc:h2:mem:other", null)).isNull();
    }

    @Test
    void namesWhatAUrlLacks() {
        assertAll(
                () -> assertThatThrownBy(() -> new AirgapDriver().connect("jdbc:airgap:postgresql", null))
                        .hasMessageContaining("names no database"),
                () -> assertThatThrownBy(() -> new AirgapDriver().connect("jdbc:airgap:postgresql:db;user=x", null))
                        .hasMessageContaining("isn't one of [schema, stubs, rules]"),
                () -> assertThatThrownBy(() -> new AirgapDriver().connect("jdbc:airgap:cobol:db", null))
                        .hasMessageContaining("couldn't open the stand-in"),
                () -> assertThatThrownBy(() -> new AirgapDriver().connect(
                        "jdbc:airgap:postgresql:db;stubs=classpath:airgap/none/stubs.txt", null))
                        .hasMessageContaining("airgap/none/stubs.txt aren't on the class path"));
    }
}
