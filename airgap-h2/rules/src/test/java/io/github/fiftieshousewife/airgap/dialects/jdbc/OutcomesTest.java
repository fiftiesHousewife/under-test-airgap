package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;

// Each statement the rules change or skip is told, with what changed it, as the stand-in runs it; one passed through
// unchanged isn't.
class OutcomesTest {

    @Test
    void tellsWhatEachRuleDidAsTheStandInRunsIt() throws Exception {
        final List<String> told = new ArrayList<>();
        final H2StandIns standIns = new H2StandIns(OutcomesTest.class.getClassLoader(),
                Dialect.named("postgresql", null)).recordingTo((ignoredSql, outcome) -> told.add(outcome));
        try (Connection standIn = (Connection) standIns.connect("outcomes", new Properties());
                Statement statement = standIn.createStatement()) {
            statement.execute("CREATE TABLE t (id INT PRIMARY KEY, c VARCHAR(10))");
            statement.execute("CREATE INDEX CONCURRENTLY t_c ON t (c)");
            statement.execute("UPDATE t SET c = 'x'");
        }
        assertThat(told).satisfiesExactly(
                rewritten -> assertThat(rewritten).startsWith("rewritten by ").containsIgnoringCase("CONCURRENTLY"),
                skipped -> assertThat(skipped).isEqualTo("skipped: it changes no rows, the table it changes having"
                        + " none"));
    }
}
