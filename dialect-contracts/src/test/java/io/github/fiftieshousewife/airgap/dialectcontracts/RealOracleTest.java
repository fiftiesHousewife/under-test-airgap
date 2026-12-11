package io.github.fiftieshousewife.airgap.dialectcontracts;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.cases.RealDatabaseCases;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.oracle.OracleContainer;
import org.testcontainers.utility.DockerImageName;

// Oracle's contract cases on Oracle Database Free in a container, each case's statements sent as written: where Oracle
// gives other than what the case says the stand-in gives, or rejects it, held to the approved differences. Run only
// by compareWithRealDatabases, with Docker, never by check or under the agent. The case's user may make users, as a
// case may switch to another schema. After each case, the session's schema is the user's own again, every object the
// user owns is dropped, one at a time, and every user a case made, so the next finds the schema empty. Oracle is given
// five minutes to start, not Testcontainers' one, which is too short where the container's CPU is limited, as in a
// Kubernetes pod.
@Tag("real-database")
@SuppressFBWarnings(value = {"SQL_INJECTION_JDBC", "SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE"},
        justification = "The comparison's own statements, naming the container's user")
class RealOracleTest {

    private static final Duration STARTING = Duration.ofMinutes(5);
    private static final String CLEARING = "BEGIN EXECUTE IMMEDIATE 'ALTER SESSION SET CURRENT_SCHEMA = \"' || USER"
            + " || '\"'; FOR each IN (SELECT object_name, object_type FROM user_objects"
            + " WHERE object_type IN ('TABLE', 'VIEW', 'SEQUENCE', 'SYNONYM', 'PROCEDURE', 'FUNCTION', 'PACKAGE',"
            + " 'TYPE')) LOOP BEGIN EXECUTE IMMEDIATE 'DROP ' || each.object_type || ' \"' || each.object_name || '\"'"
            + " || CASE each.object_type WHEN 'TABLE' THEN ' CASCADE CONSTRAINTS PURGE' WHEN 'TYPE' THEN ' FORCE' END;"
            + " EXCEPTION WHEN OTHERS THEN NULL; END; END LOOP; END;";
    private static final String USERS_MADE = "BEGIN FOR each IN (SELECT username FROM dba_users WHERE username LIKE"
            + " 'AIRGAP\\_%' ESCAPE '\\') LOOP EXECUTE IMMEDIATE 'DROP USER \"' || each.username || '\" CASCADE';"
            + " END LOOP; END;";

    @Test
    void givesWhatEachCaseSaysTheStandInGivesOrAsApproved() throws IOException, SQLException {
        final List<String> differences = new ArrayList<>();
        final DockerImageName image = DockerImageName.parse(System.getProperty("airgap.oracleImage"));
        try (OracleContainer oracle = new OracleContainer(image.asCompatibleSubstituteFor("gvenzl/oracle-free"))
                .withStartupTimeout(STARTING)) {
            oracle.start();
            try (Connection system = DriverManager.getConnection(oracle.getJdbcUrl(), "system", oracle.getPassword());
                    Connection real = DriverManager.getConnection(oracle.getJdbcUrl(), oracle.getUsername(),
                            oracle.getPassword())) {
                run(system, "GRANT CREATE USER TO " + oracle.getUsername());
                for (final Path file : cases()) {
                    differences.add(RealDatabaseCases.differenceOn(real, file, CLEARING));
                    run(system, USERS_MADE);
                }
            }
        }
        differences.removeIf(each -> each == null);
        assertThat(Contracts.approved().check("real-databases/oracle-free-23/differences.txt", differences))
                .as("Oracle Free's differences from the stand-in").isNull();
    }

    private static void run(final Connection connection, final String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static List<Path> cases() throws IOException {
        try (Stream<Path> files = Files.list(Path.of(System.getProperty("airgap.cases"), "oracle"))) {
            return files.filter(file -> file.toString().endsWith(".case")).sorted().collect(Collectors.toList());
        }
    }
}
