package io.github.fiftieshousewife.airgap.localstart.schemas;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ExistingTablesTest {

    private static String statement(final String id, final String sql) {
        return "{\"line\":\"statement\",\"id\":\"" + id + "\",\"sql\":\"" + sql + "\",\"placeholders\":[],"
                + "\"caller\":\"com.example.Dao.m(Dao.java:1)\"}";
    }

    private static String rejected(final String id, final int code) {
        return "{\"line\":\"rejected\",\"id\":\"" + id + "\",\"code\":" + code + "}";
    }

    @Test
    void aTableAStatementRanOnAndNoneWasRejectedForLackingAlreadyExisted() {
        final Recorded recorded = Recorded.of(Arrays.asList(
                statement("a", "SELECT property_value FROM database_properties WHERE property_name = ?"),
                statement("b", "SELECT d.name FROM departments d"),
                rejected("b", 42_104),
                statement("c", "SELECT e.name FROM employees e JOIN departments d ON e.dept = d.id"),
                rejected("c", 42_102),
                statement("d", "SELECT job_title FROM jobs WHERE job_id = ?"),
                statement("e", "SELECT r.name FROM regions r"),
                rejected("e", 42_001)), null);
        assertThat(ExistingTables.on(recorded)).containsExactly("database_properties", "jobs");
    }
}
