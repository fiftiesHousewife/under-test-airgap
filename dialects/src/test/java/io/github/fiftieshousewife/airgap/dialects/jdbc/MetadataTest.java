package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.util.Properties;
import org.junit.jupiter.api.Test;

// A stand-in's metadata names the database its dialect stands in for, and a version recent enough for the tools that
// check one, so they write that database's SQL; the rest is H2's own.
class MetadataTest {

    @Test
    void namesTheDatabaseTheDialectStandsInFor() throws Exception {
        try (Connection standIn = (Connection) new H2StandIns(MetadataTest.class.getClassLoader(),
                Dialect.named("postgresql", null)).connect("metadata", new Properties())) {
            final DatabaseMetaData metadata = standIn.getMetaData();
            assertAll(
                    () -> assertThat(metadata.getDatabaseProductName()).isEqualTo("PostgreSQL"),
                    () -> assertThat(metadata.getDatabaseProductVersion()).isEqualTo("16.0"),
                    () -> assertThat(metadata.getDatabaseMajorVersion()).isEqualTo(16),
                    () -> assertThat(metadata.getDatabaseMinorVersion()).isZero(),
                    () -> assertThat(metadata.getDriverName()).startsWith("H2"));
        }
    }

    @Test
    void saysItIsTheOracleVersionItsDialectGives() throws Exception {
        try (Connection standIn = (Connection) new H2StandIns(MetadataTest.class.getClassLoader(),
                Dialect.named("oracle", null)).connect("metadata_oracle", new Properties())) {
            final DatabaseMetaData metadata = standIn.getMetaData();
            assertAll(
                    () -> assertThat(metadata.getDatabaseProductName()).isEqualTo("Oracle"),
                    () -> assertThat(metadata.getDatabaseProductVersion()).isEqualTo("19.0"),
                    () -> assertThat(metadata.getDatabaseMajorVersion()).isEqualTo(19));
        }
    }
}
