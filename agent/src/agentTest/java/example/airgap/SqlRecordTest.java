package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// With sql: record, a JVM's agent records each distinct statement it sends to its databases, once, as its shape:
// no value written in a statement or bound to one is recorded; the code that sent it is named; a statement the
// database rejected is recorded with the error; each column read by its name from a statement's results, by a plain
// statement's query or a prepared one's, is recorded against it, and the setter each placeholder's value is bound by.
// Without sql: record, nothing is written.
@Timeout(value = 60, unit = TimeUnit.SECONDS)
class SqlRecordTest {

    private static JavaRuns.Result run(final Path folder, final String settings) throws IOException,
            InterruptedException {
        final Path file = folder.resolve("airgap.yaml");
        Files.write(file, settings.getBytes(StandardCharsets.UTF_8));
        final String agent = System.getProperty("airgap.test.agent");
        return JavaRuns.run(JavaRuns.java(), "-Xbootclasspath/a:" + agent, "-javaagent:" + agent + "=settings=" + file
                + ";report=" + folder.resolve("calls.jsonl") + ";project=example.airgap.", "-cp",
                System.getProperty("java.class.path"), SqlStatements.class.getName());
    }

    @Test
    void recordsEachStatementsShapeOnceWithNoValues(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final JavaRuns.Result run = run(folder, "sql: record\n");
        final List<String> lines = Files.readAllLines(folder.resolve("calls-sql.jsonl"), StandardCharsets.UTF_8);
        final String all = String.join("\n", lines);
        assertAll(
                () -> assertThat(run.exitCode).as(run.output).isZero(),
                () -> assertThat(all).doesNotContain("4111", "secret", "private", "'open'", "shipped"),
                () -> assertThat(lines.stream().filter(line -> line.contains("\"line\":\"statement\""))).extracting(
                        line -> line.replaceAll(".*\"sql\":\"([^\"]*)\".*", "$1")).containsExactly(
                        "CREATE TABLE orders(id BIGINT PRIMARY KEY, status VARCHAR(10), note VARCHAR(50))",
                        "INSERT INTO orders VALUES(?, ?, ?)",
                        "UPDATE orders SET status = ? WHERE id = ?",
                        "SELECT * FROM orders WHERE status IN(?)",
                        "SELECT * FROM orders WHERE id = ?",
                        "SELECT total FROM invoices"),
                () -> assertThat(lines).allMatch(line -> !line.contains("\"line\":\"statement\"")
                        || line.contains("\"caller\":\"example.airgap.SqlStatements.main(") && line.contains(
                                "\"dialect\":\"h2\"")),
                () -> assertThat(lines).anyMatch(line -> line.contains("\"line\":\"rejected\"")
                        && line.contains("\"code\":42102")),
                () -> assertThat(lines.stream().filter(line -> line.contains("\"line\":\"column\""))).extracting(
                        line -> line.replaceAll(".*\"column\":\"([^\"]*)\",\"read_as\":\"([^\"]*)\".*", "$1 $2"))
                        .containsExactly("id getLong", "status getString", "note getString"),
                () -> assertThat(lines.stream().filter(line -> line.contains("\"line\":\"bound\""))).extracting(
                        line -> line.replaceAll(".*\"position\":(\\d+),\"set_as\":\"([^\"]*)\".*", "$1 $2"))
                        .containsExactly("1 setLong", "2 setString", "3 setString", "1 setObject(java.lang.Long)",
                                "3 setNull(12)", "1 setLong"));
    }

    @Test
    void recordsNothingUnlessAsked(@TempDir final Path folder) throws IOException, InterruptedException {
        final JavaRuns.Result run = run(folder, "mode: refuse\n");
        assertAll(
                () -> assertThat(run.exitCode).as(run.output).isZero(),
                () -> assertThat(folder.resolve("calls-sql.jsonl")).doesNotExist());
    }
}
