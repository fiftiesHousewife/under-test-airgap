package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.GuardReader;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.InProcessPassingValues;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.PassingValues;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture.Member;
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

// A member table of two rows, ids 2 and 3 with status 100, a bucket table of one row, id 2 of type LOAN, and tries that
// failed on the fixtures' checks, for the tests of GuardStates
@SuppressFBWarnings(value = {"DMI_EMPTY_DB_PASSWORD", "HARD_CODE_PASSWORD", "PATH_TRAVERSAL_IN",
    "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE", "SQL_INJECTION_JDBC"},
        justification = "An H2 database in memory, made for the test; the test classes' own folder; a query built"
                + " with Sql")
final class Members {

    static final String CHECK = "MemberValidator.validateChild:25";
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 12);
    private static final String FIXTURE = "io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture.";

    private Members() {
    }

    static Connection database() throws SQLException {
        return DriverManager.getConnection("jdbc:h2:mem:members;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "INIT=RUNSCRIPT FROM 'classpath:io/github/fiftieshousewife/airgap/localstart/explore/creates/"
                + "states/members.sql'", "sa", "");
    }

    static GuardStates states(final Connection connection, final PassingValues values)
            throws SQLException, URISyntaxException {
        final File classes = new File(Member.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        return GuardStates.builder().reader(new GuardReader(new ClassPathFiles(Collections.singletonList(classes))))
                .values(values).rows(new ConditionRows(connection, Catalog.read(connection), TODAY)).build();
    }

    // The states with the fixture's own check run in this JVM
    static GuardStates states(final Connection connection) throws SQLException, URISyntaxException {
        return states(connection, new InProcessPassingValues(Members.class.getClassLoader()));
    }

    static Lookup read(final String table, final String id) {
        return Lookup.builder().table(table).column("id").value(id).found(true)
                .conditions(LookupConditions.of(Sql.of("SELECT {} FROM {} WHERE {} = ?", Sql.name("id"),
                        Sql.name(table), Sql.name("id")).toString(), Collections.singletonMap(1, id), id)
                        .orElseThrow(IllegalStateException::new)).build();
    }

    // A read as a JPA provider writes it: every name quoted and the condition in brackets
    static Lookup jpaRead(final String table, final String id) {
        return Lookup.builder().table(table).column("id").value(id).found(true)
                .conditions(LookupConditions.of(String.format(Locale.ROOT,
                        "SELECT \"id\", \"bucket_type\" FROM \"%s\" WHERE(\"id\" = ?)", table),
                        Collections.singletonMap(1, id), id).orElseThrow(IllegalStateException::new)).build();
    }

    static TryOutcome failed(final String frame, final Lookup... reads) {
        return TryOutcome.builder().status(403).fault(new Fault("The member is not active",
                FIXTURE + "MemberNotActiveException", FIXTURE + frame)).reads(Arrays.asList(reads)).build();
    }

    static int status(final Connection connection) throws SQLException {
        return status(connection, 2);
    }

    static int status(final Connection connection, final int member) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(Sql.of("SELECT {} FROM {} WHERE {} = {}",
                        Sql.name("status_enum"), Sql.name("m_member"), Sql.name("id"), Sql.number(member))
                        .toString())) {
            rows.next();
            return rows.getInt(1);
        }
    }

    static String bucketType(final Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(Sql.of("SELECT {} FROM {} WHERE {} = {}",
                        Sql.name("bucket_type"), Sql.name("m_bucket"), Sql.name("id"), Sql.number(2)).toString())) {
            rows.next();
            return rows.getString(1);
        }
    }
}
