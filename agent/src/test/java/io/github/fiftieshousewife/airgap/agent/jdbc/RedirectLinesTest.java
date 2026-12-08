package io.github.fiftieshousewife.airgap.agent.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A redirect line names a host and port and a dialect, and may name a schema file, and last, after stubs=, a file of
// procedures' stubs, each taken only from under the project's testing folder or the report's own folder, or stubs on
// the class path, and after database=, the one database to send each connection to; comments and short lines are no
// redirect.
class RedirectLinesTest {

    @Test
    void takesASchemaFileOnlyFromTheProjectsTestingFolderOrTheReportsFolder(@TempDir final Path root) {
        final Path report = root.resolve("build/airgap/local-start/calls.jsonl");
        final String kept = root.resolve("testing/airgap-schemas/books db.sql").toString();
        final String inferred = root.resolve("build/airgap/local-start/schemas/books.sql").toString();
        final String[] keptLine = RedirectLines.read("DB.Example.invalid 3306 mysql " + kept, root.toFile(), report);
        assertAll(
                () -> assertThat(keptLine).containsExactly("db.example.invalid:3306", "mysql", kept, null, null),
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

    @Test
    void takesAStubsFileAfterTheSchemaOrWithoutOne(@TempDir final Path root) {
        final Path report = root.resolve("build/airgap/local-start/calls.jsonl");
        final String schema = root.resolve("testing/airgap-schemas/billing.sql").toString();
        final String stubs = root.resolve("build/airgap/local-start/stubs-billing.txt").toString();
        assertAll(
                () -> assertThat(RedirectLines.read("db 1521 oracle " + schema + " stubs=" + stubs, root.toFile(),
                        report)).containsExactly("db:1521", "oracle", schema, stubs, null),
                () -> assertThat(RedirectLines.read("db 1521 oracle stubs=" + stubs, root.toFile(), report))
                        .containsExactly("db:1521", "oracle", null, stubs, null),
                () -> assertThat(RedirectLines.read("db 1521 oracle stubs=/etc/hosts", root.toFile(), report)[3])
                        .isNull());
    }

    @Test
    void takesStubsOnTheClassPathAndADatabaseOfLettersDigitsAndDashes(@TempDir final Path root) {
        final Path report = root.resolve("build/airgap/characterizationTest/calls.jsonl");
        assertAll(
                () -> assertThat(RedirectLines.read("orders.airgap.invalid 5432 postgresql database=orders"
                        + " stubs=classpath:airgap/orders/stubs.txt", root.toFile(), report)).containsExactly(
                        "orders.airgap.invalid:5432", "postgresql", null, "classpath:airgap/orders/stubs.txt",
                        "orders"),
                () -> assertThat(RedirectLines.read("db 5432 postgresql stubs=classpath:s.txt database=orders-2",
                        root.toFile(), report)[4]).isEqualTo("orders-2"),
                () -> assertThat(RedirectLines.read("db 5432 postgresql database=orders;INIT=RUNSCRIPT", root.toFile(),
                        report)[4]).isNull());
    }
}
