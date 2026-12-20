package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UniqueValuesTest {

    private static final String TAKEN_ID = "2075e308-d4a8-44d9-8203-f5a947b8c2f4";
    private DbRows rows;

    @BeforeEach
    void openProducts() throws SQLException {
        rows = new DbRows(WalkFixtures::walker);
        rows.open("jdbc:h2:mem:walk-unique-values;DB_CLOSE_DELAY=-1");
        run(Sql.of("CREATE TABLE {} ({} BIGINT PRIMARY KEY, {} VARCHAR(4) UNIQUE, {} VARCHAR(100), {} VARCHAR(100)"
                        + " UNIQUE)", Sql.name("m_product"), Sql.name("id"), Sql.name("short_name"),
                Sql.name("name"), Sql.name("external_id")));
        run(Sql.of("INSERT INTO {} VALUES (1, {}, {}, {})", Sql.name("m_product"), Sql.text("LPAA"), Sql.text("Loans"),
                Sql.text(TAKEN_ID)));
    }

    @AfterEach
    void closeProducts() throws SQLException {
        run(Sql.of("DROP TABLE {}", Sql.name("m_product")));
        rows.close();
    }

    @Test
    @DisplayName("A value a unique column of a made table holds, for the field of the column's name, is made fresh")
    void freshensAValueAUniqueColumnHolds() {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("shortName", "LPAA");
        body.put("name", "Loans");
        body.put("externalId", TAKEN_ID);
        body.put("description", "LPAA");
        final Map<String, Object> fresh = new UniqueValues(rows).fresh(Collections.singleton("m_product"), body);
        assertAll(
                () -> assertThat((String) fresh.get("shortName")).hasSize(4).isNotEqualTo("LPAA"),
                () -> assertThat(fresh.get("name")).isEqualTo("Loans"),
                () -> assertThat((String) fresh.get("externalId")).hasSize(36).isNotEqualTo(TAKEN_ID),
                () -> assertThat(fresh.get("description")).isEqualTo("LPAA"));
    }

    @SuppressFBWarnings(value = {"SQL_INJECTION_JDBC", "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE"},
            justification = "The test's own statements, built from constants")
    private void run(final Sql sql) throws SQLException {
        try (Statement s = rows.db.createStatement()) {
            s.execute(sql.toString());
        }
    }
}
