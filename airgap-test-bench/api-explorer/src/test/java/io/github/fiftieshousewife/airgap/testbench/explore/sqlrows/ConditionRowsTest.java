package io.github.fiftieshousewife.airgap.testbench.explore.sqlrows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Catalog;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// Rows found and made with SQL for a lending application's lookups, on an H2 database in its Postgres dialect
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD", "SQL_INJECTION_JDBC",
    "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE"},
        justification = "An H2 database in memory, made for the test; a query built with Sql")
class ConditionRowsTest {

    private static final String GENDER_LOOKUP = "select t1.id as id, t1.code_value as value from m_code_value t1"
            + " left join m_code t0 on t0.id = t1.code_id where t0.code_name = ? and t1.id = ?";
    private static final String MARKER = "1000003";
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);

    private static Connection database(final String name) throws SQLException {
        return DriverManager.getConnection("jdbc:h2:mem:" + name + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "INIT=RUNSCRIPT FROM 'classpath:io/github/fiftieshousewife/airgap/testbench/explore/sqlrows/"
                + "sqlrows.sql'", "sa", "");
    }

    private static RowConditions gender() {
        final Map<Integer, String> bound = new HashMap<>();
        bound.put(1, "Gender");
        bound.put(2, MARKER);
        return LookupConditions.of(GENDER_LOOKUP, bound, MARKER).orElseThrow(IllegalStateException::new);
    }

    @Test
    void readsTheRowsTableAndTheConditionsAJoinPutsOnTheTableItRefersTo() {
        final RowConditions conditions = gender();

        assertAll(
                () -> assertThat(conditions.getTable()).isEqualTo("m_code_value"),
                () -> assertThat(conditions.getOwn()).isEmpty(),
                () -> assertThat(conditions.getJoined()).containsExactly(JoinedRow.builder().column("code_id")
                        .table("m_code").refersTo("id").conditions(singleton("code_name", "Gender")).build()));
    }

    @Test
    void findsNoRowWhenOnlyARowOfAnotherCodeIsThere() throws SQLException {
        try (Connection connection = database("none")) {
            assertThat(new ConditionRows(connection, Catalog.read(connection), TODAY).find(gender(), "id"))
                    .isEmpty();
        }
    }

    @Test
    void makesARowCopiedFromAnotherThatMeetsTheLookupsConditions() throws SQLException {
        try (Connection connection = database("made")) {
            final ConditionRows rows = new ConditionRows(connection, Catalog.read(connection), TODAY);
            final String made = rows.make(gender(), "id");

            assertThat(new ConditionRows(connection, Catalog.read(connection), TODAY).find(gender(), "id"))
                    .contains(made);
        }
    }

    @Test
    @DisplayName("A row of an empty table refers to the lowest row of each table it refers to, by a foreign key that"
            + " may be NULL too, and holds values that fit its columns")
    void fillsARowOfAnEmptyTableWithTheLowestRowOfEachTableItRefersToAndValuesThatFitItsColumns()
            throws SQLException {
        try (Connection connection = database("empty")) {
            final ConditionRows rows = new ConditionRows(connection, Catalog.read(connection), TODAY);
            final String made = rows.make(RowConditions.builder().table("m_client").build(), "id");
            final RowConditions client = RowConditions.builder().table("m_client").own(singleton("id", made)).build();

            assertAll(
                    () -> assertThat(made).isEqualTo("1"),
                    () -> assertThat(rows.find(client, "office_id")).contains("1"),
                    () -> assertThat(rows.find(client, "account_no")).contains("a1"),
                    () -> assertThat(rows.find(client, "short_name")).contains("airg"),
                    () -> assertThat(rows.find(client, "gender_cv_id")).contains("1"));
        }
    }

    private static Map<String, String> singleton(final String column, final String value) {
        final Map<String, String> conditions = new HashMap<>();
        conditions.put(column, value);
        return conditions;
    }

    private static RowConditions office(final String id) {
        return RowConditions.builder().table("M_OFFICE").lookedUpBy("id").own(singleton("id", id)).build();
    }

    private static String officeName(final Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(Sql.of("SELECT {} FROM {} WHERE {} = {}", Sql.name("name"),
                        Sql.name("m_office"), Sql.name("id"), Sql.number(1)).toString())) {
            rows.next();
            return rows.getString(1);
        }
    }

    @Test
    void setsAColumnOfTheRowsThatMeetTheConditionsWhateverTheCaseOfTheNames() throws SQLException {
        try (Connection connection = database("set")) {
            final int changed = new ConditionRows(connection, Catalog.read(connection), TODAY).set(office("1"),
                    "NAME", "Branch");

            assertAll(
                    () -> assertThat(changed).isEqualTo(1),
                    () -> assertThat(officeName(connection)).isEqualTo("Branch"));
        }
    }

    @Test
    void setsNothingWhenNoRowMeetsTheConditions() throws SQLException {
        try (Connection connection = database("setNone")) {
            final int changed = new ConditionRows(connection, Catalog.read(connection), TODAY).set(office("99"),
                    "name", "Branch");

            assertAll(
                    () -> assertThat(changed).isZero(),
                    () -> assertThat(officeName(connection)).isEqualTo("Head Office"));
        }
    }

    @Test
    void setsNothingInATableNotInTheSchema() throws SQLException {
        try (Connection connection = database("setMissing")) {
            final ConditionRows rows = new ConditionRows(connection, Catalog.read(connection), TODAY);

            assertThatThrownBy(() -> rows.set(RowConditions.builder().table("m_missing").lookedUpBy("id")
                    .own(singleton("id", "1")).build(), "name", "x")).isInstanceOf(SQLException.class);
        }
    }
}
