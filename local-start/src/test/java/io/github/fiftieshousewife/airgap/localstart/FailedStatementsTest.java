package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// When the loop ends, it names each statement the stand-in refused when sent, then each it failed to run, as the agent
// recorded them, with H2's error and the code that sent it, even when the start was ready with no call refused; but not
// a migration tool asking for its own table before making it, which the real database refuses too.
class FailedStatementsTest {

    @Test
    void namesEachStatementRefusedWhenSentOrFailedWhenRun(@TempDir final Path folder) throws IOException {
        final File report = folder.resolve("calls.jsonl").toFile();
        Files.write(folder.resolve("calls-sql.jsonl"), Arrays.asList(
                "{\"line\":\"statement\",\"id\":\"0123456789abcdef\",\"sql\":\"INSERT INTO ofSecurityAuditLog"
                        + " VALUES(?, ?)\",\"dialect\":\"oracle\",\"how\":\"prepareStatement\",\"placeholders\":[],"
                        + "\"via\":\"jdbc\",\"caller\":\"org.example.Audit.log(Audit.java:44)\","
                        + "\"run\":\"local-start\"}",
                "{\"line\":\"rejected\",\"id\":\"0123456789abcdef\",\"code\":42102}",
                "{\"line\":\"failed\",\"id\":\"0123456789abcdef\",\"code\":22004}",
                "{\"line\":\"failed\",\"id\":\"fedcba9876543210\",\"code\":22018}"), StandardCharsets.UTF_8);
        final String said = FailedStatements.in(report);
        assertAll(
                () -> assertThat(said).contains("rejected when they were sent", "failed when run on H2",
                        "\n  42102: INSERT INTO ofSecurityAuditLog VALUES(?, ?) (from",
                        "\n  22004: INSERT INTO ofSecurityAuditLog VALUES(?, ?) (from"
                                + " org.example.Audit.log(Audit.java:44))",
                        "\n  22018: statement fedcba9876543210"),
                () -> assertThat(said.indexOf("42102")).isLessThan(said.indexOf("22004")),
                () -> assertThat(FailedStatements.in(folder.resolve("none/calls.jsonl").toFile())).isEmpty());
    }

    @Test
    void leavesOutAMigrationToolAskingForItsOwnTableBeforeMakingIt(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve("calls-sql.jsonl"), Arrays.asList(
                "{\"line\":\"statement\",\"id\":\"00000000000000aa\",\"sql\":\"SELECT COUNT(*) FROM"
                        + " public.databasechangeloglock\",\"caller\":\"liquibase.Lock.check(Lock.java:1)\"}",
                "{\"line\":\"rejected\",\"id\":\"00000000000000aa\",\"code\":42102}"), StandardCharsets.UTF_8);
        assertThat(FailedStatements.in(folder.resolve("calls.jsonl").toFile())).isEmpty();
    }
}
