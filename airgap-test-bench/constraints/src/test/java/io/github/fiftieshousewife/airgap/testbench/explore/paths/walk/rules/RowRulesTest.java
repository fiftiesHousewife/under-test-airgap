package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Catalog;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Assembled;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Refused;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Saves;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD"},
        justification = "An in-memory H2 with its own user")
class RowRulesTest {

    private static final String URL = "jdbc:h2:mem:branches;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;INIT=RUNSCRIPT FROM "
            + "'classpath:io/github/fiftieshousewife/airgap/testbench/explore/paths/walk/rules/branches.sql'";
    private static final List<PathTo> PATHS = WalkFixtures.walker()
            .paths(Type.getInternalName(Saves.class), "create", "(Ljava/lang/String;)Ljava/lang/Object;");
    private static final RowRules ROWS = new RowRules(WalkFixtures.walker());

    @Test
    @DisplayName("Each constraint the annotations declare on a column the body reaches is a rule on the body's field")
    void readsEachConstraintOnAColumnTheBodyReaches() {
        assertThat(shown(ROWS.of(PATHS, null))).containsExactlyInAnyOrder(
                "m_branch.name not null REQUIRED [name] from the entity's annotations",
                "m_branch.name unique SIMPLE [name] from the entity's annotations",
                "m_branch.name at most 100 characters SIMPLE [name] from the entity's annotations",
                "m_branch.code at most 20 characters SIMPLE [code] from the entity's annotations",
                "m_branch.office_id not null REQUIRED [officeId] from the entity's annotations",
                "m_branch.office_id a row of m_office PREREQUISITE [officeId] from the entity's annotations",
                "m_branch(office_id, code) unique COMPLEX [code, officeId] from the entity's annotations");
    }

    @Test
    @DisplayName("The catalog's constraints are the rules where it holds the row's table, the annotations still "
            + "mapping each field to its column")
    void readsTheCatalogsConstraintsWhereItHoldsTheTable() throws SQLException {
        assertThat(shown(ROWS.of(PATHS, catalog()))).containsExactlyInAnyOrder(
                "m_branch.name not null REQUIRED [name] from the database's catalog",
                "m_branch.name at most 80 characters SIMPLE [name] from the database's catalog",
                "m_branch.code not null REQUIRED [code] from the database's catalog",
                "m_branch.code at most 20 characters SIMPLE [code] from the database's catalog",
                "m_branch.office_id not null REQUIRED [officeId] from the database's catalog",
                "m_branch.office_id a row of m_office PREREQUISITE [officeId] from the database's catalog",
                "m_branch(office_id, code) unique COMPLEX [code, officeId] from the database's catalog");
    }

    @Test
    @DisplayName("Each difference between the annotations and the catalog on a column the body reaches is listed")
    void listsEachDifferenceBetweenTheAnnotationsAndTheCatalog() throws SQLException {
        assertThat(ROWS.disagreements(PATHS, catalog())).containsExactlyInAnyOrder(
                "m_branch.name unique: true by the annotations, false by the catalog",
                "m_branch.name length: 100 by the annotations, 80 by the catalog",
                "m_branch.code may be null: true by the annotations, false by the catalog");
    }

    @Test
    @DisplayName("A row an assembler returns, made by a static factory in each branch, keeps each column's body field")
    void followsTheColumnsOfARowAnAssemblerMakesInEachBranch() {
        assertThat(shown(ROWS.of(pathsOf(Assembled.class), null)))
                .containsExactlyInAnyOrder(
                        "m_note.title not null REQUIRED [title] from the entity's annotations",
                        "m_note.title at most 50 characters SIMPLE [title] from the entity's annotations");
    }

    @Test
    @DisplayName("The catalog is read for the tables of the rows the endpoint saves")
    void namesTheTablesOfTheRowsSaved() {
        assertThat(ROWS.tables(PATHS)).containsExactly("m_branch");
    }

    @Test
    @DisplayName("A saved row's rules end the request with what a catch around the save throws in place of the "
            + "refusal, leaving out what it throws only for a type the refusal isn't, when everything it may throw has "
            + "one status, else with the repository's own exception's")
    void takesTheStatusFromTheCatchAroundTheSave() {
        assertAll(
                () -> assertThat(statuses("create")).containsOnly(409),
                () -> assertThat(statuses("createThroughAHandler")).containsOnly(409),
                () -> assertThat(statuses("createThroughAMapping")).containsOnly(409),
                () -> assertThat(statuses("createEitherWay")).containsOnly(500));
    }

    private static Set<Integer> statuses(final String handler) {
        return ROWS.of(WalkFixtures.walker()
                                .paths(Type.getInternalName(Refused.class), handler,
                                        "(Ljava/lang/String;)Ljava/lang/Object;"),
                        null)
                .stream()
                .map(Rule::getStatus)
                .collect(Collectors.toSet());
    }

    private static List<PathTo> pathsOf(final Class<?> handler) {
        return WalkFixtures.walker()
                .paths(Type.getInternalName(handler), "create", "(Ljava/lang/String;)Ljava/lang/Object;");
    }

    private static Catalog catalog() throws SQLException {
        try (Connection connection = DriverManager.getConnection(URL, "sa", "")) {
            return Catalog.read(connection, ROWS.tables(PATHS)::contains);
        }
    }

    private static List<String> shown(final List<Rule> rules) {
        return rules.stream()
                .map(r -> String.format(Locale.ROOT, "%s %s %s %s %s", r.getSite(), r.getCode(), r.getKind(),
                        r.getFields(), r.getDecided().written()))
                .collect(Collectors.toList());
    }
}
