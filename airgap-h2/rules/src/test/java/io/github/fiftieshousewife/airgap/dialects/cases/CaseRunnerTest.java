package io.github.fiftieshousewife.airgap.dialects.cases;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A project's own cases are checked as the built-in ones are, and the run fails naming each that doesn't hold. */
class CaseRunnerTest {

    @TempDir
    Path folder;

    private void write(final String name, final String text) throws IOException {
        Files.write(folder.resolve(name), text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void failsNamingEachCaseThatDoesntHold() throws IOException {
        write("holds.case", "-- run\nSELECT 1\n-- gives\n1\n");
        write("wrong-answer.case", "-- run\nSELECT 1\n-- gives\n2\n");
        write("wrong-rewrite.case", "-- run\nSELECT 1\n-- becomes\nSELECT 2\n");
        write("not-sql.case", "-- run\nNOT SQL AT ALL\n");
        assertThatThrownBy(() -> CaseRunner.main("postgresql", "-", folder.toString()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("wrong-answer: gave [1]").hasMessageContaining("wrong-rewrite: became SELECT 1")
                .hasMessageContaining("not-sql:").hasMessageNotContaining("holds");
    }

    @Test
    void passesWhenEveryCaseHoldsOrThereAreNone() throws IOException {
        write("holds.case", "-- given\nCREATE TABLE t (a INT)\n/\n-- run\nINSERT INTO t VALUES (1)\n-- then\n"
                + "SELECT a FROM t\n-- gives\n1\n");
        assertAll(
                () -> assertThatCode(() -> CaseRunner.main("postgresql", folder.toString(), folder.toString()))
                        .doesNotThrowAnyException(),
                () -> assertThatCode(() -> CaseRunner.main("postgresql", "-", folder.resolve("none").toString()))
                        .doesNotThrowAnyException());
    }
}
