package io.github.fiftieshousewife.airgap.dialects.calls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.jdbc.H2StandIns;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.Date;
import java.sql.Types;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// After a stubbed call has run, its out parameters are read by index or by name as the getter's type: the answering
// case's value for an out parameter, the value given for an inout one the case gives none, null read as null or zero
// with wasNull true; and a function's call, {? = call f(?)}, reads the case's status as its first parameter.
class OutParametersTest {

    private static final String STUBS = String.join("\n", "procedure\tbilling.post_invoice",
            "parameter\tcustomer_id\tin", "parameter\tinvoice_id\tout", "parameter\tdue\tout",
            "parameter\tnote\tinout", "parameter\tdiscount\tout",
            "case", "out\tinvoice_id\t1001", "out\tdue\t2030-01-31", "out\tdiscount\t\\N",
            "procedure\tbilling.balance", "parameter\tcustomer_id\tin",
            "case", "when\tcustomer_id\t1", "status\t12.5");

    private static Connection standIn(final Path folder) throws Exception {
        final Path stubs = Files.write(folder.resolve("stubs.txt"), STUBS.getBytes(StandardCharsets.UTF_8));
        return (Connection) new H2StandIns(OutParametersTest.class.getClassLoader(),
                Dialect.named("sqlserver", null).withStubs(stubs.toFile())).connect("outs", new Properties());
    }

    @Test
    void readsEachOutParameterByIndexOrName(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder);
                CallableStatement call = connection.prepareCall("{call billing.post_invoice(?, ?, ?, ?, ?)}")) {
            call.setInt(1, 1);
            call.registerOutParameter(2, Types.INTEGER);
            call.registerOutParameter("due", Types.DATE);
            call.setString("@note", "rush");
            call.registerOutParameter(5, Types.NUMERIC);
            call.execute();
            final int discount = call.getInt(5);
            final boolean discountNull = call.wasNull();
            assertAll(
                    () -> assertThat(call.getInt(2)).isEqualTo(1001),
                    () -> assertThat(call.getLong("invoice_id")).isEqualTo(1001L),
                    () -> assertThat(call.getDate("DUE")).isEqualTo(Date.valueOf("2030-01-31")),
                    () -> assertThat(call.getString(4)).isEqualTo("rush"),
                    () -> assertThat(discount).isZero(),
                    () -> assertThat(discountNull).isTrue(),
                    () -> assertThat(call.getBigDecimal(5)).isNull());
        }
    }

    @Test
    void readsAFunctionsStatusAsItsFirstParameter(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder);
                CallableStatement call = connection.prepareCall("{? = call billing.balance(?)}")) {
            call.registerOutParameter(1, Types.NUMERIC);
            call.setInt(2, 1);
            call.execute();
            assertAll(
                    () -> assertThat(call.getBigDecimal(1)).isEqualByComparingTo(new BigDecimal("12.5")),
                    () -> assertThat(call.getObject(1)).isEqualTo(new BigDecimal("12.5")),
                    () -> assertThat(call.getResultSet()).isNull());
        }
    }
}
