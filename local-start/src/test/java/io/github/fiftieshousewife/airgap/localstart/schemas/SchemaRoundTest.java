package io.github.fiftieshousewife.airgap.localstart.schemas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.schemas.check.StatementChecks;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.Verdicts;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.MappedTable;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.starting.StartResult;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// After each start, the schema of a database the loop infers is inferred from the SQL recorded sent to it, in its
// dialect, and written with a made-up row a table to the loop's folder, with every piece of evidence beside it; the
// same schema again is nothing new, and a table it made stays its own once statements run on it. A schema the project
// keeps is the one made, and none is inferred for it. Every statement is checked in H2 against what was inferred: a
// column H2 says is missing is added, and the verdict written.
class SchemaRoundTest {

    private static final MappedTable VISITS = new MappedTable("visits", "Visit.java", Collections.emptyList());
    private static final StartResult READY = new StartResult(true, null, Collections.<String>emptyList());
    private static final ExternalSystem BOOKS = ExternalSystem.builder().id("books")
            .addresses(Collections.singletonList("jdbc:mysql://db.example.invalid:3306/library")).schema("infer")
            .build();

    private static String statement(final String id, final String dialect, final String sql) {
        return "{\"line\":\"statement\",\"id\":\"" + id + "\",\"sql\":\"" + sql + "\",\"dialect\":\"" + dialect
                + "\",\"placeholders\":[\"param\"],\"caller\":\"com.example.BookDao.find(BookDao.java:9)\"}";
    }

    // The record of a start's SQL beside its report, as the agent writes it on an empty stand-in
    private static File record(final File report) throws IOException {
        final File record = SchemaRound.recordOf(report);
        Files.createDirectories(record.getParentFile().toPath());
        Files.write(record.toPath(), Arrays.asList(statement("a", "mysql", "SELECT * FROM book_info WHERE book_id = ?"),
                "{\"line\":\"rejected\",\"id\":\"a\",\"code\":42104}",
                "{\"line\":\"column\",\"id\":\"a\",\"column\":\"title\",\"read_as\":\"getString\"}",
                statement("b", "mysql", "INSERT INTO book_info VALUES(NULL, ?)"),
                statement("c", "postgresql", "SELECT x FROM elsewhere")), StandardCharsets.UTF_8);
        return record;
    }

    @Test
    void writesTheInferredSchemaWithARowATableUntilNothingIsNew(@TempDir final Path root) throws IOException,
            InterruptedException {
        final File report = root.resolve("build/local-start/calls.jsonl").toFile();
        final File record = record(report);
        final SchemaFiles files = new SchemaFiles(root.toFile(), report.getParentFile());
        final SchemaRound round = SchemaRound.builder().systems(Collections.singletonList(BOOKS)).files(files)
                .record(record).build();
        final List<String> first = round.build(READY);
        final String written = new String(Files.readAllBytes(files.inferred(BOOKS).toPath()), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(first).containsExactly("books: 1 tables, 2 columns, 1 with a type to choose;"
                        + " not checked in H2, in " + files.inferred(BOOKS)),
                () -> assertThat(record.getName()).isEqualTo("calls-sql.jsonl"),
                () -> assertThat(written).startsWith("-- airgap-schema: dialect=mysql\n")
                        .contains("CREATE TABLE book_info (\n    book_id bigint AUTO_INCREMENT,")
                        .contains("INSERT INTO book_info (title) VALUES ('airgap');\n").doesNotContain("elsewhere"),
                () -> assertThat(round.build(READY)).isEmpty(),
                () -> assertThat(files.infers(BOOKS)).isTrue(),
                () -> assertThat(files.of(ExternalSystem.builder().id("books").build())).isNull());
    }

    @Test
    void keepsATableItMadeWhenStatementsThenRunOnIt(@TempDir final Path root) throws IOException, InterruptedException {
        final File report = root.resolve("build/local-start/calls.jsonl").toFile();
        final SchemaFiles files = new SchemaFiles(root.toFile(), report.getParentFile());
        final SchemaRound round = SchemaRound.builder().systems(Collections.singletonList(BOOKS)).files(files)
                .record(record(report)).mapped(Collections.singletonList(VISITS)).build();
        round.build(READY);
        Files.write(SchemaRound.recordOf(report).toPath(), Arrays.asList(SchemaRound.LAUNCH_MARK, statement("v",
                "mysql", "SELECT id FROM visits WHERE id = ?")), StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        round.build(READY);
        assertThat(files.inferred(BOOKS)).content().contains("CREATE TABLE visits (", "CREATE TABLE book_info (");
    }

    @Test
    void writesEveryPieceOfEvidenceBesideTheSchema(@TempDir final Path root) throws IOException,
            InterruptedException {
        final File report = root.resolve("build/local-start/calls.jsonl").toFile();
        final SchemaFiles files = new SchemaFiles(root.toFile(), report.getParentFile());
        SchemaRound.builder().systems(Collections.singletonList(BOOKS)).files(files).record(record(report)).build()
                .build(READY);
        assertThat(text(files.evidence(BOOKS).toPath())).startsWith("{\"$schema\":")
                .contains("\"dialect\":\"mysql\",\"tables\":[{\"name\":\"book_info\",\"written\":true")
                .contains("\"name\":\"title\",\"type\":")
                .contains("\"callers\":[\"com.example.BookDao.find(BookDao.java:9)\"]");
    }

    @Test
    void makesTheSchemaTheProjectKeepsAndInfersNone(@TempDir final Path root) throws IOException,
            InterruptedException {
        Files.createDirectories(root.resolve(SchemaFiles.KEPT));
        final Path kept = root.resolve(SchemaFiles.KEPT).resolve("books.sql");
        Files.write(kept, "CREATE TABLE book_info (book_id bigint);\n".getBytes(StandardCharsets.UTF_8));
        final SchemaFiles files = new SchemaFiles(root.toFile(), root.resolve("build").toFile());
        final SchemaRound round = SchemaRound.builder().systems(Collections.singletonList(BOOKS)).files(files)
                .record(root.resolve("none-sql.jsonl").toFile()).build();
        assertAll(
                () -> assertThat(files.of(BOOKS)).isEqualTo(kept.toFile()),
                () -> assertThat(files.infers(BOOKS)).isFalse(),
                () -> assertThat(round.build(READY)).isEmpty());
    }

    private static String text(final Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    // The check, as H2 would answer: isbn is missing from what the first statement reads. The quotes reach printf
    // bare, since Linux's sh (dash) prints a backslashed quote as it is, backslash and all
    private static StatementChecks checks(final Path root) {
        return StatementChecks.builder().root(root.toFile()).timeLimitSeconds(30).command(Arrays.asList("sh", "-c",
                "printf '2.5.252\\na\\t42122\\tColumn \"isbn\" not found\\nb\\t0\\t\\n' > \"$5\"", "check"))
                .build();
    }

    @Test
    void addsTheColumnsH2SaysAreMissingAndWritesItsVerdict(@TempDir final Path root) throws IOException,
            InterruptedException {
        final File report = root.resolve("build/local-start/calls.jsonl").toFile();
        final SchemaFiles files = new SchemaFiles(root.toFile(), report.getParentFile());
        final List<String> built = SchemaRound.builder().systems(Collections.singletonList(BOOKS)).files(files)
                .record(record(report)).checks(checks(root)).verdicts(new Verdicts(report.getParentFile())).build()
                .build(READY);
        final String verdict = text(report.toPath().resolveSibling(Verdicts.FILE));
        assertAll(
                () -> assertThat(built.get(0)).contains("1 tables, 3 columns", "; 1 of 2 statements compile in H2"
                        + " (h2-compatibility.json)\n  1 more are the application's: SQL no database accepts, or a"
                        + " table or column that isn't there"),
                () -> assertThat(text(files.inferred(BOOKS).toPath()))
                        .contains("    isbn varchar(255), -- airgap: choose a type: no evidence of its type;"
                                + " only named; airgap: named only by H2"),
                () -> assertThat(files.inferred(BOOKS).toPath().resolveSibling("books.statements.tsv"))
                        .hasContent("a\tSELECT * FROM book_info WHERE book_id = ?\nb\tINSERT INTO book_info"
                                + " VALUES(NULL, ?)"),
                () -> assertThat(verdict).startsWith("{\"h2\":\"2.5.252\",\"systems\":{\"books\":{\"schema\":")
                        .contains("\"judged\":2,\"compiled\":1,", "\"verdict\":\"rejected\",\"code\":42122,"));
    }
}
