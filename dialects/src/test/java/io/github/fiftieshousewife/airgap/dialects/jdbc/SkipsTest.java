package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;

// Each skip is told, with why: one a skip of the dialect's finds, plain or prepared, which then does nothing; and a
// prepared statement H2 rejects while it changes nothing, which is deferred.
class SkipsTest {

    @Test
    void tellsEachSkipAndWhy() throws Exception {
        final List<String> told = new ArrayList<>();
        final H2StandIns standIns = new H2StandIns(SkipsTest.class.getClassLoader(),
                Dialect.named("postgresql", null)).recordingTo((ignoredSql, outcome) -> told.add(outcome));
        try (Connection standIn = (Connection) standIns.connect("skips", new Properties());
                Statement statement = standIn.createStatement();
                PreparedStatement extension = standIn.prepareStatement(
                        "CREATE EXTENSION IF NOT EXISTS \"uuid-ossp\"")) {
            statement.execute("CREATE TABLE books (title VARCHAR(10))");
            final boolean ran = extension.execute();
            standIn.prepareStatement("UPDATE books SET title = no_such_function(title)").close();
            assertAll(
                    () -> assertThat(ran).isFalse(),
                    () -> assertThat(told).containsExactly("skipped by ^CREATE EXTENSION IF NOT EXISTS \"?uuid-ossp\"?",
                            "skipped after H2 rejected it, while the table it changes has no rows"));
        }
    }
}
