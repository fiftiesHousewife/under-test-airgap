package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.microsoft.sqlserver.jdbc.SQLServerDriver;
import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import oracle.jdbc.OracleDriver;
import org.junit.jupiter.api.Test;

// A stand-in's metadata names its driver as the application's own driver names itself, with that driver's version,
// since applications check it (some tell one database from another by it).
class DriverNameTest {

    // What the stand-in's metadata says of its driver: name, version, major and minor version, and the database
    private static List<Object> metadata(final String dialect, final Object driver) throws IOException, SQLException {
        try (Connection standIn = connected(dialect, driver)) {
            final DatabaseMetaData said = standIn.getMetaData();
            return Arrays.asList(said.getDriverName(), said.getDriverVersion(), said.getDriverMajorVersion(),
                    said.getDriverMinorVersion(), said.getDatabaseProductName());
        }
    }

    @SuppressWarnings("PMD.AvoidCatchingGenericException") // JDBC by reflection declares Exception
    private static Connection connected(final String dialect, final Object driver) throws IOException, SQLException {
        try {
            return (Connection) new H2StandIns(DriverNameTest.class.getClassLoader(), Dialect.named(dialect, null))
                    .asDriver(driver).connect("driver_" + dialect, new Properties());
        } catch (SQLException | RuntimeException thrown) {
            throw thrown;
        } catch (Exception other) {
            throw new IOException(other);
        }
    }

    @Test
    void namesTheDriverTheStandInTookThePlaceOf() throws IOException, SQLException {
        final List<Object> oracle = metadata("oracle", new OracleDriver());
        final List<Object> sqlServer = metadata("sqlserver",
                new SQLServerDriver());
        final List<Object> sybase = metadata("sybase", new net.sourceforge.jtds.jdbc.Driver());
        assertAll(
                () -> assertThat(oracle.get(0)).isEqualTo("Oracle JDBC driver"),
                () -> assertThat(oracle.get(1).toString()).startsWith("23.26"),
                () -> assertThat(oracle.get(2)).isEqualTo(23),
                () -> assertThat(sqlServer.get(0)).isEqualTo("Microsoft JDBC Driver 13.6 for SQL Server"),
                () -> assertThat(sqlServer.get(3)).isEqualTo(6),
                () -> assertThat(sybase.get(0))
                        .isEqualTo("jTDS Type 4 JDBC Driver for MS SQL Server and Sybase"),
                () -> assertThat(sybase.get(1).toString()).startsWith("1.3"),
                () -> assertThat(sybase.get(4)).isEqualTo("Adaptive Server Enterprise"));
    }

    @Test
    void leavesH2sOwnNameForADriverItDoesntKnow() {
        assertAll(
                () -> assertThat(metadata("postgresql", new org.h2.Driver()).get(0).toString()).startsWith("H2"),
                () -> assertThat(metadata("postgresql", null).get(0).toString()).startsWith("H2"),
                () -> assertThat(metadata("postgresql", new org.postgresql.Driver()).get(0))
                        .isEqualTo("PostgreSQL JDBC Driver"));
    }
}
