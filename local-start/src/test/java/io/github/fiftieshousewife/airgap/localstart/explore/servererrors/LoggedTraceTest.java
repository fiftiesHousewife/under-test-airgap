package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// The first stack trace an application logged is shown as its root cause, its message and the first frame of the
// application's own code, in any log format; a line naming an exception with no frame below it isn't a trace
class LoggedTraceTest {

    private static String logged(final String... lines) {
        return String.join("\n", lines);
    }

    @Test
    void showsTheRootCauseAndTheApplicationsOwnFrame() {
        final String log = logged(
                "2026-12-10 09:31:02.118 ERROR 7 --- [http-nio-8080-exec-3] o.a.c.c.C.[dispatcherServlet] : failed",
                "org.springframework.dao.DataIntegrityViolationException: could not execute statement",
                "\tat org.springframework.orm.jpa.EntityManagerFactoryUtils.convert(EntityManagerFactoryUtils.java:1)",
                "Caused by: java.lang.NullPointerException: Cannot invoke \"Loan.getId()\" because \"loan\" is null",
                "\tat java.base/java.util.Objects.requireNonNull(Objects.java:233)",
                "\tat org.example.loans.LoanWriter.create(LoanWriter.java:88)",
                "\tat org.springframework.web.servlet.FrameworkServlet.service(FrameworkServlet.java:9)",
                "\t... 42 more",
                "2026-12-10 09:31:02.200  INFO 7 --- [main] next line");
        assertThat(LoggedTrace.firstIn(log)).contains("java.lang.NullPointerException: Cannot invoke"
                + " \"Loan.getId()\" because \"loan\" is null"
                + " at org.example.loans.LoanWriter.create(LoanWriter.java:88)");
    }

    @Test
    void showsTheFirstFrameWhenEveryFrameIsALibrarysAndSkipsAMentionWithNoTrace() {
        final String log = logged("WARN retrying after java.io.IOException: reset",
                "java.lang.IllegalStateException: no tenant",
                "    at org.springframework.util.Assert.state(Assert.java:76)");
        assertAll(
                () -> assertThat(LoggedTrace.firstIn(log)).contains("java.lang.IllegalStateException: no tenant"
                        + " at org.springframework.util.Assert.state(Assert.java:76)"),
                () -> assertThat(LoggedTrace.firstIn("ERROR java.io.IOException: reset")).isEmpty());
    }

    @Test
    void readsAMessageOverSeveralLinesAndFramesLeftOutAsLogbackWritesThem() {
        final String log = logged("org.springframework.dao.DataIntegrityViolationException: could not insert",
                "\tat org.springframework.orm.jpa.Convert.convert(Convert.java:1)",
                "\t... 279 common frames omitted",
                "Caused by: org.h2.jdbc.JdbcSQLIntegrityConstraintViolationException: Referential integrity violated",
                "INSERT INTO m_config (configkey) VALUES (?) [23506-252]",
                "\tat org.h2.message.DbException.getJdbcSQLException(DbException.java:520)",
                "\tat org.example.config.ConfigWriter.save(ConfigWriter.java:41)");
        assertThat(LoggedTrace.firstIn(log)).contains("org.h2.jdbc.JdbcSQLIntegrityConstraintViolationException:"
                + " Referential integrity violated at org.example.config.ConfigWriter.save(ConfigWriter.java:41)");
    }
}
