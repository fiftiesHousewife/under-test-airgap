package io.github.fiftieshousewife.airgap.agent.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A redirect line names a host and port and a dialect, and may name a schema file, which is taken only from under the
// project's testing folder or the report's own folder; comments and short lines are no redirect.
class RedirectLinesTest {

    @Test
    void takesASchemaFileOnlyFromTheProjectsTestingFolderOrTheReportsFolder(@TempDir final Path root) {
        final Path report = root.resolve("build/airgap/local-start/calls.jsonl");
        final String kept = root.resolve("testing/airgap-schemas/books db.sql").toString();
        final String inferred = root.resolve("build/airgap/local-start/schemas/books.sql").toString();
        final String[] keptLine = RedirectLines.read("DB.Example.invalid 3306 mysql " + kept, root.toFile(), report);
        assertAll(
                () -> assertThat(keptLine).containsExactly("db.example.invalid:3306", "mysql", kept),
                () -> assertThat(RedirectLines.read("db 5432 postgresql " + inferred, root.toFile(), report)[2])
                        .isEqualTo(inferred),
                () -> assertThat(RedirectLines.read("db 5432 postgresql", root.toFile(), report)[2]).isNull(),
                () -> assertThat(RedirectLines.read("db 5432 postgresql " + root.resolve("testing/../elsewhere.sql"),
                        root.toFile(), report)[2]).isNull(),
                () -> assertThat(RedirectLines.read("db 5432 postgresql /etc/passwd", root.toFile(), report)[2])
                        .isNull(),
                () -> assertThat(RedirectLines.read("db 5432 postgresql ../x.sql", root.resolve("nowhere").toFile(),
                        Paths.get("calls.jsonl"))[2]).isNull(),
                () -> assertThat(RedirectLines.read("# db 5432 postgresql", root.toFile(), report)).isEmpty(),
                () -> assertThat(RedirectLines.read("db 5432", root.toFile(), report)).isEmpty());
    }
}
