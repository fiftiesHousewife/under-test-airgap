package io.github.fiftieshousewife.airgap.agent.readonly;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class QueryTextTest {

    @ParameterizedTest
    @ValueSource(strings = {"SELECT * FROM loan WHERE id = ?", "  select 1", "-- the client\nSELECT name FROM client",
        "/* hint */ (SELECT 1) UNION (SELECT 2)", "SELECT * FROM loan FOR UPDATE",
        "WITH open AS (SELECT * FROM loan) SELECT * FROM open", "VALUES 1", "EXPLAIN SELECT 1"})
    void countsAQueryAsOnlyReading(final String sql) {
        assertThat(QueryText.isQuery(sql)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"INSERT INTO loan VALUES (?)", "update loan set status = 1", "DELETE FROM loan",
        "MERGE INTO loan USING x ON (1 = 1)", "{call schedule(?)}", "CALL schedule(?)", "BEGIN schedule; END;",
        "SELECT * INTO copy FROM loan", "WITH gone AS (DELETE FROM loan RETURNING *) SELECT * FROM gone",
        "CREATE TABLE t (id INT)", "TRUNCATE TABLE loan", "SET SCHEMA other", ""})
    void countsAnythingElseAsWriting(final String sql) {
        assertThat(QueryText.isQuery(sql)).isFalse();
    }
}
