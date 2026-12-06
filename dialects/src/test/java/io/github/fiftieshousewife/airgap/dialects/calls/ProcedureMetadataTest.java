package io.github.fiftieshousewife.airgap.dialects.calls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.jdbc.H2StandIns;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

// A stand-in with procedures' stubs answers getProcedures and getProcedureColumns from them, as the database's driver
// does, so Spring's SimpleJdbcCall, reading the metadata, calls them: on Oracle, a package's procedure, its out value
// returned by name; on SQL Server, a procedure's rows, its @RETURN_VALUE passed over. An Oracle function returning a
// cursor gives its return value first, as OTHER named REF CURSOR, its package as the catalog.
class ProcedureMetadataTest {

    private static final String STUBS = String.join("\n", "procedure\tbilling.post_invoice",
            "parameter\tcustomer_id\tin\tinteger", "parameter\tinvoice_id\tout\tinteger",
            "case", "when\tcustomer_id\t1", "out\tinvoice_id\t1001",
            "procedure\tdbo.open_orders", "parameter\t@customer_id\tin\tint",
            "case", "when\tcustomer_id\t7", "rows\torder_id\tinteger", "row\t31", "row\t32",
            "procedure\thr.refcur_pkg.incrementsalary", "parameter\tpercent\tin\tnumber",
            "case", "rows\tsalary\tinteger", "into\treturn", "row\t5000");

    private static Connection standIn(final Path folder, final String dialect) throws Exception {
        final Path stubs = Files.write(folder.resolve("stubs.txt"), STUBS.getBytes(StandardCharsets.UTF_8));
        return (Connection) new H2StandIns(ProcedureMetadataTest.class.getClassLoader(),
                Dialect.named(dialect, null).withStubs(stubs.toFile())).connect(dialect, new Properties());
    }

    @Test
    void springCallsAnOraclePackagesProcedureFromItsMetadata(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder, "oracle")) {
            final Map<String, Object> out = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            out.putAll(new SimpleJdbcCall(new SingleConnectionDataSource(connection, true)).withCatalogName("billing")
                    .withProcedureName("post_invoice").execute(Collections.singletonMap("customer_id", 1)));
            assertThat(String.valueOf(out.get("invoice_id"))).isEqualTo("1001");
        }
    }

    @Test
    void springReadsASqlServerProceduresRowsFromItsMetadata(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder, "sqlserver")) {
            final Map<String, Object> out = new SimpleJdbcCall(new SingleConnectionDataSource(connection, true))
                    .withSchemaName("dbo").withProcedureName("open_orders")
                    .execute(Collections.singletonMap("customer_id", 7));
            assertThat((List<?>) out.get("#result-set-1")).hasSize(2);
        }
    }

    @Test
    void givesAnOracleFunctionsCursorFirstWithItsPackageAsTheCatalog(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder, "oracle");
                ResultSet columns = connection.getMetaData().getProcedureColumns("REFCUR_PKG", "HR",
                        "INCREMENTSALARY", null)) {
            final List<String> read = new ArrayList<>();
            while (columns.next()) {
                read.add(columns.getString("PROCEDURE_CAT") + " " + columns.getString("COLUMN_NAME") + " "
                        + columns.getInt("COLUMN_TYPE") + " " + columns.getInt("DATA_TYPE") + " "
                        + columns.getString("TYPE_NAME") + " " + columns.getInt("ORDINAL_POSITION"));
            }
            assertAll(
                    () -> assertThat(read).containsExactly("refcur_pkg null 5 1111 REF CURSOR 0",
                            "refcur_pkg percent 1 2 NUMBER 1"),
                    () -> assertThat(connection.getMetaData().getProcedures(null, null, "%").next()).isTrue());
        }
    }
}
