package io.github.fiftieshousewife.airgap.agent.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.sql.SQLException;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// A statement's dialect is its driver's, by package; one from no driver (a pool's wrapper) has none. The library it
// went through is the one nearest the driver; the code that sent it is the project's, past every library, pool and
// driver, or the first frame of the project's packages where they are given. A JDBC error's code is read from it.
class SqlFramesTest {

    private static StackTraceElement frame(final String className) {
        return new StackTraceElement(className, "run", "Some.java", 1);
    }

    @Test
    void namesTheDialectTheLibraryAndTheProjectsCode() {
        final StackTraceElement[] frames = {frame("org.postgresql.jdbc.PgStatement"), frame("com.zaxxer.hikari.Pool"),
            frame("org.springframework.jdbc.core.JdbcTemplate"), frame("org.hibernate.Session"),
            frame("com.acme.orders.OrderDao"), frame("com.acme.Main")};
        assertAll(
                () -> assertThat(SqlDialects.of("org.postgresql.jdbc.PgConnection")).isEqualTo("postgresql"),
                () -> assertThat(SqlDialects.of("org.h2.jdbc.JdbcConnection")).isEqualTo("h2"),
                () -> assertThat(SqlDialects.of("com.zaxxer.hikari.pool.HikariProxyConnection")).isNull(),
                () -> assertThat(SqlFrames.via(frames)).isEqualTo("spring-jdbc"),
                () -> assertThat(SqlFrames.via(frame("com.acme.Main"))).isEqualTo("jdbc"),
                () -> assertThat(SqlFrames.caller(Collections.<String>emptyList(), frames))
                        .isEqualTo("com.acme.orders.OrderDao.run(Some.java:1)"),
                () -> assertThat(SqlFrames.caller(Collections.singletonList("com.acme.Main"), frames))
                        .isEqualTo("com.acme.Main.run(Some.java:1)"),
                () -> assertThat(SqlFrames.caller(Collections.<String>emptyList(), frame("org.h2.Driver")))
                        .isEqualTo("(unknown)"),
                () -> assertThat(SqlErrors.codeOf(new SQLException("no", "42S02", 42102))).isEqualTo(42102),
                () -> assertThat(SqlErrors.codeOf(new IllegalStateException())).isZero());
    }
}
