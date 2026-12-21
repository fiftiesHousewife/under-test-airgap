package io.github.fiftieshousewife.airgap.testbench.explore.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.CheckClauses;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD"},
        justification = "An in-memory H2 with its own user")
class CatalogTest {

    private static final String URL = "jdbc:h2:mem:catalog;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
            + "INIT=RUNSCRIPT FROM 'classpath:io/github/fiftieshousewife/airgap/testbench/explore/catalog/catalog.sql'";

    private static Catalog read() throws SQLException {
        try (Connection connection = DriverManager.getConnection(URL, "sa", "")) {
            return Catalog.read(connection);
        }
    }

    @Test
    void readsEachTableAndItsForeignKeysWithWhetherEachMayBeNull() throws SQLException {
        final Catalog catalog = read();

        assertAll(
                () -> assertThat(catalog.names()).containsExactlyInAnyOrder("office", "loan_group", "client"),
                () -> assertThat(catalog.foreignKeys()).extracting(ForeignKey::toString, ForeignKey::isNullable)
                        .containsExactlyInAnyOrder(
                                tuple("client.office_id -> office", false),
                                tuple("client.group_id -> loan_group", true)));
    }

    @Test
    void readsWhetherEachColumnIsAnIdentityHasADefaultIsUniqueOrIsInAUniqueKey() throws SQLException {
        final Map<String, Column> client = read().tables().stream().filter(table -> "client".equals(table.getName()))
                .findFirst().orElseThrow(IllegalStateException::new).getColumns().stream()
                .collect(Collectors.toMap(Column::getName, Function.identity()));

        assertAll(
                () -> assertThat(client.get("id").isIdentity()).isTrue(),
                () -> assertThat(client.get("status").isDefaulted()).isTrue(),
                () -> assertThat(client.get("status").isNullable()).isFalse(),
                () -> assertThat(client.get("external_id").isUnique()).isTrue(),
                () -> assertThat(client.get("display_name").isUnique()).isFalse(),
                () -> assertThat(client.get("display_name").isInUniqueKey()).isTrue(),
                () -> assertThat(client.get("status").isInUniqueKey()).isFalse());
    }

    @Test
    @DisplayName("Only the tables asked for are read, each with its unique keys over several columns")
    void readsTheTablesAskedForWithTheirUniqueKeysOverSeveralColumns() throws SQLException {
        try (Connection connection = DriverManager.getConnection(URL, "sa", "")) {
            final Catalog catalog = Catalog.read(connection, "client"::equals);
            assertAll(
                    () -> assertThat(catalog.names()).containsExactly("client"),
                    () -> assertThat(catalog.uniqueKeys("client"))
                            .containsExactly(Arrays.asList("display_name", "office_id")));
        }
    }

    // A CHECK on one column is kept on it, as CheckClauses reads it; one over two columns, a rule across fields, isn't
    @Test
    void readsTheCheckOnEachColumnAloneAndWhatItAllows() throws SQLException {
        final Map<String, Column> columns = read().tables().stream().flatMap(table -> table.getColumns().stream()
                .map(column -> Map.entry(table.getName() + "." + column.getName(), column)))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        assertAll(
                () -> assertThat(CheckClauses.of(columns.get("office.kind").getCheck()))
                        .hasValueSatisfying(declared -> assertThat(declared.getAllowed())
                                .containsExactly("HEAD", "BRANCH")),
                () -> assertThat(CheckClauses.of(columns.get("office.staff").getCheck()))
                        .hasValueSatisfying(declared -> assertThat(declared.getLimits())
                                .containsEntry("minimum", "1").containsEntry("maximum", "500")),
                () -> assertThat(columns.get("client.status").getCheck()).isNull());
    }
}
