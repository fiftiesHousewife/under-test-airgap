package io.github.fiftieshousewife.airgap.dialects.calls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.jdbc.H2StandIns;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The stubs' metadata rows: on SQL Server each parameter named with its @ after @RETURN_VALUE, a column pattern keeping
// only the parameters it matches; on Oracle a function giving only a status returning a NUMBER, a procedure's type 1
// and a function's 2, an empty catalog matching only a procedure in no package, another package none, and a schema
// matching a stub naming that schema or none.
class ProcedureRowsTest {

    private static final String STUBS = String.join("\n", "procedure\tdbo.open_orders",
            "parameter\tcustomer_id\tin\tint", "parameter\t@total\tout\tmoney", "case", "rows\tid\tinteger",
            "procedure\tbilling.balance", "parameter\tcustomer_id\tin", "case", "status\t12.5",
            "procedure\thr.jobs.list_jobs", "procedure\tpurge_jobs", "case");

    private static Connection standIn(final Path folder, final String dialect) throws Exception {
        final Path stubs = Files.write(folder.resolve("stubs.txt"), STUBS.getBytes(StandardCharsets.UTF_8));
        return (Connection) new H2StandIns(ProcedureRowsTest.class.getClassLoader(),
                Dialect.named(dialect, null).withStubs(stubs.toFile())).connect(dialect, new Properties());
    }

    private static List<String> read(final ResultSet rows, final String... columns) throws SQLException {
        final List<String> read = new ArrayList<>();
        try (ResultSet each = rows) {
            while (each.next()) {
                final StringBuilder row = new StringBuilder();
                for (final String column : columns) {
                    row.append(row.length() == 0 ? "" : " ").append(each.getString(column));
                }
                read.add(row.toString());
            }
        }
        return read;
    }

    @Test
    void namesSqlServersParametersWithTheirAtAfterTheReturnValue(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder, "sqlserver")) {
            final DatabaseMetaData metadata = connection.getMetaData();
            assertAll(
                    () -> assertThat(read(metadata.getProcedureColumns(null, "dbo", "open_orders", null),
                            "COLUMN_NAME", "COLUMN_TYPE", "DATA_TYPE", "TYPE_NAME", "ORDINAL_POSITION"))
                            .containsExactly("@RETURN_VALUE 5 4 INT 0", "@customer_id 1 4 INT 1",
                                    "@total 4 2 MONEY 2"),
                    () -> assertThat(read(metadata.getProcedureColumns(null, "DBO", "OPEN%", "@tot%"),
                            "COLUMN_NAME")).containsExactly("@total"));
        }
    }

    @Test
    void matchesOraclesPackagesAndSchemasAsItsDriverDoes(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder, "oracle")) {
            final DatabaseMetaData metadata = connection.getMetaData();
            assertAll(
                    () -> assertThat(read(metadata.getProcedureColumns("BILLING", null, "BALANCE", null),
                            "COLUMN_NAME", "COLUMN_TYPE", "TYPE_NAME")).containsExactly("null 5 NUMBER",
                            "customer_id 1 null"),
                    () -> assertThat(read(metadata.getProcedures(null, null, "%"), "PROCEDURE_NAME",
                            "PROCEDURE_TYPE")).containsExactlyInAnyOrder("open_orders 1", "balance 2",
                            "list_jobs 1", "purge_jobs 1"),
                    () -> assertThat(read(metadata.getProcedures("", null, "%"), "PROCEDURE_NAME"))
                            .containsExactly("purge_jobs"),
                    () -> assertThat(read(metadata.getProcedures("OTHER", null, "%"), "PROCEDURE_NAME")).isEmpty(),
                    () -> assertThat(read(metadata.getProcedures("JOBS", "SALES", "%"), "PROCEDURE_NAME")).isEmpty(),
                    () -> assertThat(read(metadata.getProcedures("JOBS", "HR", "LIST%"), "PROCEDURE_NAME"))
                            .containsExactly("list_jobs"));
        }
    }
}
