package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each read of the record says whether a statement was refused or failed among the lines it gained, so a request's
// server error can be put down to the stand-in.
class StatementsTest {

    @Test
    void saysWhetherAStatementWasRefusedOrFailedSinceLastRead(@TempDir final Path folder) throws IOException {
        final Path record = folder.resolve("calls-sql.jsonl");
        final Statements statements = new Statements(record.toFile());
        add(record, "{\"line\":\"statement\",\"id\":\"a\",\"sql\":\"SELECT 1\"}");
        statements.gained();
        final boolean first = statements.troubled();
        add(record, "{\"line\":\"failed\",\"id\":\"a\",\"code\":22004}");
        statements.gained();
        final boolean second = statements.troubled();
        statements.gained();
        assertAll(
                () -> assertThat(first).isFalse(),
                () -> assertThat(second).isTrue(),
                () -> assertThat(statements.troubled()).isFalse());
    }

    private static void add(final Path record, final String line) throws IOException {
        Files.write(record, Collections.singletonList(line), StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                StandardOpenOption.APPEND);
    }
}
