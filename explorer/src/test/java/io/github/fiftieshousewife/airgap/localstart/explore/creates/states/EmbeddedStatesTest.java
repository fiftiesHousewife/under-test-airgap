package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.NullEmbedded;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.embedded.Assembling;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.ConditionRows;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import java.io.File;
import java.net.URISyntaxException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import org.junit.jupiter.api.Test;

// A try that failed on a NullPointerException at the fixture's read of an embedded object: the row of its entity's
// table the try's SQL found has the object's columns filled, once
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD", "PATH_TRAVERSAL_IN",
    "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE", "SQL_INJECTION_JDBC"},
        justification = "An H2 database in memory, made for the test; the test classes' own folder; SQL built with Sql")
class EmbeddedStatesTest {

    private static final String FIXTURE = "io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture"
            + ".embedded.Assembling.";
    private static final String TABLE = "m_product_terms";

    @Test
    void fillsTheEmbeddedColumnsOfTheRowTheTryFoundOnce() throws SQLException, URISyntaxException {
        assertThat(triedTwice(Sql.of("1, NULL, NULL"))).isEqualTo("true false FALSE 1");
    }

    // A NullPointerException at the read of an embedded object may come from another null on the same line: columns
    // that hold values keep them
    @Test
    void leavesColumnsThatHoldValuesAsTheyAre() throws SQLException, URISyntaxException {
        assertThat(triedTwice(Sql.of("1, TRUE, 7"))).isEqualTo("false false TRUE 7");
    }

    // Whether the first try and the second changed the row, then the row's embedded columns
    private static String triedTwice(final Sql row) throws SQLException, URISyntaxException {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:embedded;MODE=PostgreSQL;"
                + "DATABASE_TO_LOWER=TRUE", "sa", "");
                Statement statement = connection.createStatement()) {
            statement.execute(Sql.of("CREATE TABLE {} ({} BIGINT PRIMARY KEY, {} BOOLEAN, {} INT)", Sql.name(TABLE),
                    Sql.name("id"), Sql.name("pre_closure_penal_applicable"), Sql.name("penaltype")).toString());
            statement.execute(Sql.of("INSERT INTO {} VALUES ({})", Sql.name(TABLE), row).toString());
            final EmbeddedStates states = new EmbeddedStates(new NullEmbedded(new ClassFiles(new ClassPathFiles(
                    Collections.singletonList(classes())))), new ConditionRows(connection, Catalog.read(connection),
                    LocalDate.of(2026, 12, 13)));
            final boolean changed = states.test(failed());
            final boolean again = states.test(failed());
            final String filled = filled(statement);
            statement.execute(Sql.of("DROP TABLE {}", Sql.name(TABLE)).toString());
            return String.format(Locale.ROOT, "%s %s %s", changed, again, filled);
        }
    }

    private static String filled(final Statement statement) throws SQLException {
        try (ResultSet row = statement.executeQuery(Sql.of("SELECT {}, {} FROM {}",
                Sql.name("pre_closure_penal_applicable"), Sql.name("penaltype"), Sql.name(TABLE)).toString())) {
            row.next();
            return row.getString(1) + " " + row.getString(2);
        }
    }

    private static TryOutcome failed() {
        final Lookup read = Lookup.builder().table(TABLE).column("id").value("1").found(true)
                .conditions(LookupConditions.of(Sql.of("SELECT * FROM {} WHERE {} = ?", Sql.name(TABLE),
                        Sql.name("id")).toString(), Collections.singletonMap(1, "1"), "1")
                        .orElseThrow(IllegalStateException::new)).build();
        return TryOutcome.builder().status(500).fault(new Fault("detail is null", "java.lang.NullPointerException",
                FIXTURE + "applicable:16").withFrames(Arrays.asList(FIXTURE + "applicable:16",
                FIXTURE + "assemble:12"))).reads(Collections.singletonList(read)).build();
    }

    private static File classes() throws URISyntaxException {
        return new File(Assembling.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    }
}
