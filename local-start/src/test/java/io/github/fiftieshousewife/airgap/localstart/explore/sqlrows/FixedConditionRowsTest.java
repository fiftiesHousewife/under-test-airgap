package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// Lookups whose SQL writes a value rather than binding it: an active code value, and an office not closed. The only
// code value there is inactive, and the only office closed, so a row made for each must set what the lookup wrote
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD"},
        justification = "An H2 database in memory, made for the test")
class FixedConditionRowsTest {

    private static final String ACTIVE_LOOKUP = "select t1.id from m_code_value t1 where t1.code_id = ? and t1.id = ?"
            + " and t1.is_active = true";
    private static final String OPEN_LOOKUP = "select id, name from m_office where id = ? and closed_date is null";
    private static final String MARKER = "1000005";
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 12);

    private static Connection database(final String name) throws SQLException {
        return DriverManager.getConnection("jdbc:h2:mem:" + name + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "INIT=RUNSCRIPT FROM 'classpath:io/github/fiftieshousewife/airgap/localstart/explore/sqlrows/"
                + "sqlrows.sql'", "sa", "");
    }

    private static RowConditions active() {
        final Map<Integer, String> bound = new HashMap<>();
        bound.put(1, "2");
        bound.put(2, MARKER);
        return LookupConditions.of(ACTIVE_LOOKUP, bound, MARKER).orElseThrow(IllegalStateException::new);
    }

    private static RowConditions open() {
        return LookupConditions.of(OPEN_LOOKUP, Collections.singletonMap(1, MARKER), MARKER)
                .orElseThrow(IllegalStateException::new);
    }

    // Whether a row met the conditions before one was made, and whether a reading that, unlike the one that made it,
    // may find it, finds the row made
    private static List<Boolean> madeAndFound(final String name, final RowConditions conditions) throws SQLException {
        try (Connection connection = database(name)) {
            final ConditionRows before = new ConditionRows(connection, Catalog.read(connection), TODAY);
            final boolean found = before.find(conditions, "id").isPresent();
            final String made = before.make(conditions, "id");
            return Arrays.asList(found, new ConditionRows(connection, Catalog.read(connection), TODAY)
                    .find(conditions, "id").filter(made::equals).isPresent());
        }
    }

    @Test
    void readsAValueWrittenAsTrueAndAColumnSaidToBeNullAsConditions() {
        assertAll(
                () -> assertThat(active().getOwn()).containsEntry("is_active", "true").containsEntry("code_id", "2"),
                () -> assertThat(open().getOwn()).containsEntry("closed_date", null));
    }

    @Test
    void makesARowThatMeetsAConditionWrittenAsTrue() throws SQLException {
        assertThat(madeAndFound("active", active())).containsExactly(false, true);
    }

    @Test
    void makesARowWhoseColumnIsNullWhereTheLookupSaysSo() throws SQLException {
        assertThat(madeAndFound("open", open())).containsExactly(false, true);
    }
}
