package io.github.fiftieshousewife.airgap.dialects.calls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.jdbc.H2StandIns;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.Types;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// On H2 in SQL Server's dialect, a stubbed procedure called with Transact-SQL's EXEC is answered as one called in the
// escape form: through prepareCall, its arguments named in any order and its out parameter read back; and through
// prepareStatement, its rows read from executeQuery, and a method it can't answer refused as a feature not supported.
class ExecTest {

    private static final String STUBS = String.join("\n", "procedure\tdbo.post_invoice",
            "parameter\t@customer_id\tin", "parameter\t@invoice_id\tout", "parameter\t@note\tin",
            "case", "when\tcustomer_id\tc7", "out\tinvoice_id\t1001",
            "procedure\tdbo.open_orders", "parameter\t@customer_id\tin",
            "case", "when\tcustomer_id\t7", "rows\torder_id\tinteger", "row\t31", "row\t32");

    private static Connection standIn(final Path folder) throws Exception {
        final Path stubs = Files.write(folder.resolve("stubs.txt"), STUBS.getBytes(StandardCharsets.UTF_8));
        return (Connection) new H2StandIns(ExecTest.class.getClassLoader(),
                Dialect.named("sqlserver", null).withStubs(stubs.toFile())).connect("exec", new Properties());
    }

    @Test
    void answersAnExecPreparedAsACallWithItsArgumentsNamed(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder);
                CallableStatement call = connection.prepareCall(
                        "EXEC dbo.post_invoice @note = 'rush', @invoice_id = ? OUTPUT, @customer_id = ?")) {
            call.registerOutParameter(1, Types.INTEGER);
            call.setString(2, "c7");
            call.execute();
            assertThat(call.getInt(1)).isEqualTo(1001);
        }
    }

    @Test
    void answersAnExecPreparedAsAStatementWithItsRows(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder);
                PreparedStatement exec = connection.prepareStatement("exec dbo.open_orders ?")) {
            exec.setInt(1, 7);
            try (ResultSet rows = exec.executeQuery()) {
                final boolean first = rows.next();
                final int order = rows.getInt("order_id");
                final boolean second = rows.next();
                assertAll(
                        () -> assertThat(first).isTrue(),
                        () -> assertThat(order).isEqualTo(31),
                        () -> assertThat(second).isTrue(),
                        () -> assertThatThrownBy(exec::getParameterMetaData)
                                .isInstanceOf(SQLFeatureNotSupportedException.class));
            }
        }
    }
}
