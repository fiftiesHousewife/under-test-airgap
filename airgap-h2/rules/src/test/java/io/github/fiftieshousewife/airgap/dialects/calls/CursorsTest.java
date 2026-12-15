package io.github.fiftieshousewife.airgap.dialects.calls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.jdbc.H2StandIns;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Rows a case gives into an out parameter are its value, a cursor, read as a result set through getObject, by index
// or name, with or without the type asked for, and left out of the call's own results; and a call written as an
// Oracle anonymous block of one call, BEGIN p(?, ?); END;, is answered as the escape form is. Rows into "return" are
// a function's return value, read as parameter 1.
class CursorsTest {

    private static final String STUBS = String.join("\n", "procedure\thr.emp_pkg.list_jobs",
            "parameter\tdepartment_id\tin", "parameter\tjobs\tout", "case",
            "rows\tjob_id\tvarchar(10)\tsalary\tinteger", "into\tjobs", "row\tIT_PROG\t9000", "row\tIT_QA\t7000",
            "procedure\trefcur_pkg.incrementsalary", "parameter\tpercent\tin", "case",
            "rows\temployee_id\tinteger\tsalary\tinteger", "into\treturn", "row\t103\t9900");

    private static Connection standIn(final Path folder) throws Exception {
        final Path stubs = Files.write(folder.resolve("stubs.txt"), STUBS.getBytes(StandardCharsets.UTF_8));
        return (Connection) new H2StandIns(CursorsTest.class.getClassLoader(),
                Dialect.named("oracle", null).withStubs(stubs.toFile())).connect("cursors", new Properties());
    }

    @Test
    void readsACursorOutParameterAsAResultSet(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder);
                CallableStatement call = connection.prepareCall("{call hr.emp_pkg.list_jobs(?, ?)}")) {
            call.setInt(1, 60);
            call.registerOutParameter(2, -10);
            final boolean results = call.execute();
            final ResultSet jobs = (ResultSet) call.getObject(2);
            jobs.next();
            final String first = jobs.getString("job_id");
            jobs.next();
            assertAll(
                    () -> assertThat(results).isFalse(),
                    () -> assertThat(call.getResultSet()).isNull(),
                    () -> assertThat(first).isEqualTo("IT_PROG"),
                    () -> assertThat(jobs.getInt("SALARY")).isEqualTo(7000),
                    () -> assertThat(jobs.next()).isFalse(),
                    () -> assertThat(call.getObject("jobs", ResultSet.class).next()).isTrue());
        }
    }

    @Test
    void answersACallWrittenAsAnAnonymousBlock(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder);
                CallableStatement call = connection.prepareCall("BEGIN hr.emp_pkg.list_jobs(60, ?); END;")) {
            call.registerOutParameter(1, -10);
            call.execute();
            assertThat(((ResultSet) call.getObject(1)).next()).isTrue();
        }
    }

    @Test
    void readsAFunctionsReturnedCursorAsParameterOne(@TempDir final Path folder) throws Exception {
        try (Connection connection = standIn(folder);
                CallableStatement call = connection.prepareCall("begin ? := refcur_pkg.incrementsalary(?); end;")) {
            call.registerOutParameter(1, -10);
            call.setInt(2, 10);
            call.execute();
            final ResultSet raised = (ResultSet) call.getObject(1);
            raised.next();
            assertAll(
                    () -> assertThat(raised.getInt("employee_id")).isEqualTo(103),
                    () -> assertThat(raised.getInt("salary")).isEqualTo(9900),
                    () -> assertThat(call.getResultSet()).isNull());
        }
    }
}
