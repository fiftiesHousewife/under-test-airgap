package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import org.h2.jdbc.JdbcConnection;
import org.junit.jupiter.api.Test;

// Nothing a stand-in hands out leads back to H2's own connection: a statement's connection, a result's statement and
// the metadata's connection are the stand-in's, so the rules still apply through them; and the stand-in unwraps to
// itself alone, as a real database's connection would.
class BackReferencesTest {

    private static Connection standIn(final String name) throws Exception {
        return (Connection) new H2StandIns(BackReferencesTest.class.getClassLoader(),
                Dialect.named("postgresql", null)).connect(name, new Properties());
    }

    @Test
    void leadsBackOnlyToTheStandInsOwnObjects() throws Exception {
        try (Connection connection = standIn("back_references"); Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery("SELECT 1")) {
            assertAll(
                    () -> assertThat(statement.getConnection()).isSameAs(connection),
                    () -> assertThat(results.getStatement()).isSameAs(statement),
                    () -> assertThat(connection.getMetaData().getConnection()).isSameAs(connection),
                    () -> assertThat(connection.unwrap(Connection.class)).isSameAs(connection),
                    () -> assertThat(connection.isWrapperFor(JdbcConnection.class)).isFalse(),
                    () -> assertThatThrownBy(() -> connection.unwrap(JdbcConnection.class))
                            .isInstanceOf(SQLException.class));
        }
    }

    @Test
    void appliesTheRulesThroughAStatementsConnection() throws Exception {
        try (Connection connection = standIn("back_references_rules");
                Statement statement = connection.createStatement();
                Statement again = statement.getConnection().createStatement()) {
            assertThat(again.execute("CREATE EXTENSION IF NOT EXISTS \"uuid-ossp\"")).isFalse();
        }
    }
}
