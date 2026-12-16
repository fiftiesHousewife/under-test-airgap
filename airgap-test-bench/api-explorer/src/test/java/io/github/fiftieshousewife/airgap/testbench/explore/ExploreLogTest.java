package io.github.fiftieshousewife.airgap.testbench.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.console.Progress;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Page;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.SourcesLog;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each try's line keeps, for a server error, the exception its request met and the cause the loop gave it
class ExploreLogTest {

    private static final String THROWN = "org.springframework.dao.DataIntegrityViolationException: PreparedStatement"
            + "Callback, caused by Division by zero: \"0.000000\" at JdbcTemplate.translateException:1549"
            + " (the application's own fault)";

    @Test
    void keepsTheExceptionAServerErrorsRequestMet(@TempDir final Path folder) throws IOException {
        final URL url = URI.create("http://localhost:8080/api/search/advance").toURL();
        final Path file = folder.resolve("explore.jsonl");
        try (ExploreLog log = new ExploreLog(file.toFile(), false)) {
            log.sent(Route.mapped("POST", url), new Page(url, 500, "{\"status\":500}").threw(THROWN, ""), 0);
        }
        assertThat(new String(Files.readAllBytes(file), StandardCharsets.UTF_8))
                .contains("\"thrown\":\"org.springframework.dao.DataIntegrityViolationException: PreparedStatement"
                        + "Callback, caused by Division by zero: \\\"0.000000\\\" at JdbcTemplate");
    }

    @Test
    @DisplayName("A loop's first run writes when each request was sent, and starts the sources log afresh")
    void writesWhenEachRequestWasSentAndStartsTheSourcesLogAfresh(@TempDir final Path folder) throws IOException {
        final URL url = URI.create("http://localhost:8080/api/offices").toURL();
        final Path file = folder.resolve("explore.jsonl");
        final Path sources = Files.write(folder.resolve(SourcesLog.FILE), "{}\n".getBytes(StandardCharsets.UTF_8));
        final Clock clock = Clock.fixed(Instant.parse("2026-12-16T15:00:00Z"), ZoneOffset.UTC);
        try (ExploreLog log = new ExploreLog(file.toFile(), false).showing(Progress.NONE, clock)) {
            log.sent(Route.mapped("POST", url), new Page(url, 200, "{}"), 0);
        }

        assertAll(
                () -> assertThat(new String(Files.readAllBytes(file), StandardCharsets.UTF_8))
                        .startsWith("{\"sent_at\":\"2026-12-16T15:00:00Z\","),
                () -> assertThat(sources).doesNotExist());
    }
}
