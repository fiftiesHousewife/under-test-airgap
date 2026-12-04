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
// recorded them, with H2's error and the code that sent it, even when the start was ready with no call refused. Found
// by the Openfire trial, whose audit log's inserts and offline messages failed on the stand-in, and whose Sybase
// queries with LIMIT were refused, while Openfire carried on and the loop said all was well.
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
                () -> assertThat(said).contains("refused when they were sent", "failed when run on the stand-in",
                        "\n  42102: INSERT INTO ofSecurityAuditLog VALUES(?, ?) (from",
                        "\n  22004: INSERT INTO ofSecurityAuditLog VALUES(?, ?) (from"
                                + " org.example.Audit.log(Audit.java:44))",
                        "\n  22018: statement fedcba9876543210"),
                () -> assertThat(said.indexOf("42102")).isLessThan(said.indexOf("22004")),
                () -> assertThat(FailedStatements.in(folder.resolve("none/calls.jsonl").toFile())).isEmpty());
    }
}
