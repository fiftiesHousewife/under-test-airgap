package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;

// A stand-in tells its listener each statement as the application sent it, before the rules rewrite it, in the
// dialect it stands in for, and then how it ended: 0 if it ran, H2's error if H2 rejected it.
class StatementListenerTest {

    // A listener that tells what it is told
    private static StatementListener telling(final List<String> told) {
        return new StatementListener() {
            @Override
            public int started(final String dialect, final String sql, final String how) {
                told.add(dialect + " " + how + ": " + sql);
                return told.size();
            }

            @Override
            public void ended(final int entered, final int errorCode) {
                told.add("ended " + entered + " with " + errorCode);
            }
        };
    }

    @Test
    void tellsEachStatementAsSentAndHowItEnded() throws Exception {
        final List<String> told = new ArrayList<>();
        final StatementListener listener = telling(told);
        try (Connection standIn = (Connection) new H2StandIns(StatementListenerTest.class.getClassLoader(),
                Dialect.named("postgresql", null)).listeningTo(listener).connect("listener", new Properties());
                Statement statement = standIn.createStatement()) {
            statement.execute("CREATE TABLE t (c VARCHAR(5))");
            statement.execute("CREATE INDEX CONCURRENTLY t_c ON t (c)");
            assertThatThrownBy(() -> statement.execute("SELECT nothing FROM nowhere")).isInstanceOf(SQLException.class);
        }
        assertThat(told).containsExactly(
                "postgresql execute: CREATE TABLE t (c VARCHAR(5))", "ended 1 with 0",
                "postgresql execute: CREATE INDEX CONCURRENTLY t_c ON t (c)", "ended 3 with 0",
                "postgresql execute: SELECT nothing FROM nowhere", "ended 5 with 42102");
    }
}
