package io.github.fiftieshousewife.airgap.dialectcontracts;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.dialects.cases.RealDatabaseCases;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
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
// by compareWithRealDatabases, with Docker, never by check or under the agent. After each case, every object the
// case's user owns is dropped, one at a time, so the next finds the schema empty.
@Tag("real-database")
class RealOracleTest {

    private static final String CLEARING = "BEGIN FOR each IN (SELECT object_name, object_type FROM user_objects"
            + " WHERE object_type IN ('TABLE', 'VIEW', 'SEQUENCE', 'SYNONYM', 'PROCEDURE', 'FUNCTION', 'PACKAGE',"
            + " 'TYPE')) LOOP BEGIN EXECUTE IMMEDIATE 'DROP ' || each.object_type || ' \"' || each.object_name || '\"'"
            + " || CASE each.object_type WHEN 'TABLE' THEN ' CASCADE CONSTRAINTS PURGE' WHEN 'TYPE' THEN ' FORCE' END;"
            + " EXCEPTION WHEN OTHERS THEN NULL; END; END LOOP; END;";

    @Test
    void givesWhatEachCaseSaysTheStandInGivesOrAsApproved() throws IOException, SQLException {
        final List<String> differences = new ArrayList<>();
        final DockerImageName image = DockerImageName.parse(System.getProperty("airgap.oracleImage"));
        try (OracleContainer oracle = new OracleContainer(image.asCompatibleSubstituteFor("gvenzl/oracle-free"))) {
            oracle.start();
            try (Connection real = DriverManager.getConnection(oracle.getJdbcUrl(), oracle.getUsername(),
                    oracle.getPassword())) {
                for (final Path file : cases()) {
                    differences.add(RealDatabaseCases.differenceOn(real, file, CLEARING));
                }
            }
        }
        differences.removeIf(each -> each == null);
        assertThat(Contracts.approved().check("real-databases/oracle-free-23/differences.txt", differences))
                .as("Oracle Free's differences from the stand-in").isNull();
    }

    private static List<Path> cases() throws IOException {
        try (Stream<Path> files = Files.list(Path.of(System.getProperty("airgap.cases"), "oracle"))) {
            return files.filter(file -> file.toString().endsWith(".case")).sorted().collect(Collectors.toList());
        }
    }
}
