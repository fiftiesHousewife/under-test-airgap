package io.github.fiftieshousewife.airgap.localstart.databases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A system's procedures' stubs, one JSON file each in testing/airgap-procedures/<system>/, are checked and written as
// the text file the agent reads, a line a fact, its fields URL-encoded and a null written \N, and named on the
// system's redirect lines; a system with none has no file, and a stub not as its schema says (a when naming no in
// parameter, an out or rows into naming no out parameter, a parameter named return) is refused, naming it. Rows into
// return are a function's return value.
class ProcedureStubsTest {

    private static final String STUB = "{\"procedure\": \"billing.invoice_lines\", \"parameters\": ["
            + "{\"name\": \"customer_id\", \"type\": \"integer\", \"direction\": \"in\"},"
            + "{\"name\": \"total\", \"direction\": \"out\"}],"
            + " \"cases\": [{\"when\": {\"customer_id\": 1}, \"out\": {\"total\": 15.5}, \"status\": 0,"
            + " \"answers\": [{\"rows\": {\"columns\":"
            + " [[\"amount\", \"numeric(10, 2)\"], [\"note\", \"varchar(20)\"]], \"values\": [[12.50, \"it's paid\"],"
            + " [3, null]]}}]}, {\"answers\": [{\"error\": {\"code\": 20001, \"message\": \"ORA-20001: none\"}}]}]}";

    private static ExternalSystem billing(final Path root) throws IOException {
        return LocalStartSettings.parse("{\"systems\": [{\"id\": \"billing\", \"addresses\":"
                + " [\"jdbc:oracle:thin:@db.example.invalid:1521/BILL\"], \"approach\": \"h2-in-dialect\"}]}",
                root.toFile()).getSystems().get(0);
    }

    private static void keep(final Path root, final String name, final String json) throws IOException {
        final Path folder = Files.createDirectories(root.resolve("testing/airgap-procedures/billing"));
        Files.write(folder.resolve(name), json.getBytes(StandardCharsets.UTF_8));
    }

    // The stubs kept under the folder, written into it
    private static File stubsIn(final Path folder) throws IOException {
        return ProcedureStubs.write(Fixtures.of(folder.toFile(), null), folder.toFile(), billing(folder));
    }

    @Test
    void writesEachStubAsTheLinesTheAgentReads(@TempDir final Path root) throws IOException {
        keep(root, "invoice_lines.json", STUB);
        final File written = stubsIn(root);
        assertAll(
                () -> assertThat(Files.readAllLines(written.toPath(), StandardCharsets.UTF_8)).containsExactly(
                        "procedure\tbilling.invoice_lines", "parameter\tcustomer_id\tin\tinteger",
                        "parameter\ttotal\tout", "case", "when\tcustomer_id\t1", "out\ttotal\t15.5", "status\t0",
                        "rows\tamount\tnumeric%2810%2C+2%29\tnote\tvarchar%2820%29",
                        "row\t12.5\tit%27s+paid", "row\t3\t\\N", "case", "error\t20001\tORA-20001%3A+none"),
                () -> assertThat(DialectStandIns.withStubs(Collections.singletonList("db 1521 oracle"), written))
                        .containsExactly("db 1521 oracle stubs=" + written.getAbsolutePath()),
                () -> assertThat(ProcedureStubs.write(Fixtures.of(root.resolve("none").toFile(), null),
                        root.toFile(), billing(root))).isNull());
    }

    @Test
    void refusesAStubNotAsItsSchemaSays(@TempDir final Path root) throws IOException {
        keep(root, "bad.json", STUB.replace("\"customer_id\": 1}", "\"total\": 1}"));
        final Path other = root.resolve("other");
        keep(other, "bad-out.json", STUB.replace("\"total\": 15.5", "\"customer_id\": 2"));
        final Path named = root.resolve("named");
        keep(named, "bad-name.json", STUB.replace("\"name\": \"total\"", "\"name\": \"@Return\""));
        final Path into = root.resolve("into");
        keep(into, "bad-into.json", STUB.replace("\"values\": [[12.50",
                "\"into\": \"customer_id\", \"values\": [[12.50"));
        assertAll(
                () -> assertThatThrownBy(() -> stubsIn(root))
                        .isInstanceOf(IOException.class).hasMessageContaining("bad.json")
                        .hasMessageContaining("names total, no in parameter"),
                () -> assertThatThrownBy(() -> stubsIn(other))
                        .isInstanceOf(IOException.class).hasMessageContaining("names customer_id, no out parameter"),
                () -> assertThatThrownBy(() -> stubsIn(into))
                        .isInstanceOf(IOException.class).hasMessageContaining("into customer_id, no out parameter"),
                () -> assertThatThrownBy(() -> stubsIn(named))
                        .isInstanceOf(IOException.class).hasMessageContaining("can't be named @Return"));
    }

    @Test
    void takesRowsIntoReturnAsAFunctionsValue(@TempDir final Path root) throws IOException {
        keep(root, "invoice_lines.json",
                STUB.replace("\"values\": [[12.50", "\"into\": \"return\", \"values\": [[12.50"));
        final File written = stubsIn(root);
        assertThat(Files.readAllLines(written.toPath(), StandardCharsets.UTF_8)).contains("into\treturn");
    }
}
