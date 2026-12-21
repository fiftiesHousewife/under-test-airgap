package example.airgap.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import example.airgap.JavaRuns;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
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

    // What the lines of a kind record, each as the expression's groups make it
    private static List<String> each(final List<String> lines, final String kind, final String groups) {
        return lines.stream().filter(line -> line.contains("\"line\":\"" + kind + "\""))
                .map(line -> Pattern.compile(groups).matcher(line).replaceAll("$1 $2").trim())
                .collect(Collectors.toList());
    }

    @Test
    void recordsEachStatementsShapeOnceWithNoValues(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final JavaRuns.Result run = run(folder, "sql: record\n");
        final List<String> lines = Files.readAllLines(folder.resolve("calls-sql.jsonl"), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(run.exitCode).as(run.output).isZero(),
                () -> assertThat(String.join("\n", lines)).doesNotContain("4111", "secret", "private", "'open'",
                        "shipped"),
                () -> assertThat(each(lines, "statement", ".*\"sql\":\"([^\"]*)\"().*")).containsExactly(
                        "CREATE TABLE orders(id BIGINT PRIMARY KEY, status VARCHAR(10), note VARCHAR(50))",
                        "INSERT INTO orders VALUES(?, ?, ?)", "UPDATE orders SET status = ? WHERE id = ?",
                        "SELECT * FROM orders WHERE status IN(?)", "SELECT * FROM orders WHERE id = ?",
                        "SELECT total FROM invoices"),
                () -> assertThat(each(lines, "statement", ".*\"dialect\":\"([^\"]*)\".*\"caller\":\"(example\\"
                        + ".airgap\\.jdbc\\.SqlStatements)\\.[^\"]*\".*"))
                        .containsOnly("h2 example.airgap.jdbc.SqlStatements"),
                () -> assertThat(each(lines, "rejected", ".*\"code\":(\\d+)().*")).containsExactly("42102"));
    }

    @Test
    void recordsTheColumnsReadByNameAndTheSettersOfBoundValues(@TempDir final Path folder)
            throws IOException, InterruptedException {
        run(folder, "sql: record\n");
        final List<String> lines = Files.readAllLines(folder.resolve("calls-sql.jsonl"), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(each(lines, "column", ".*\"column\":\"([^\"]*)\",\"read_as\":\"([^\"]*)\".*"))
                        .containsExactly("id getLong", "status getString", "note getString"),
                () -> assertThat(each(lines, "bound", ".*\"position\":(\\d+),\"set_as\":\"([^\"]*)\".*"))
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
