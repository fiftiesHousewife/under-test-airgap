package io.github.fiftieshousewife.airgap.localstart.schemas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.StartResult;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// After each start, the schema of a database the loop infers is inferred from the SQL recorded sent to it, in its
// dialect, and written with a made-up row a table to the loop's folder; the same schema again is nothing new. A
// schema the project keeps is the one made, and the loop infers none for it.
class SchemaRoundTest {

    private static final StartResult READY = new StartResult(true, null, Collections.<String>emptyList());
    private static final ExternalSystem BOOKS = ExternalSystem.builder().id("books")
            .addresses(Collections.singletonList("jdbc:mysql://db.example.invalid:3306/library")).schema("infer")
            .build();

    private static String statement(final String id, final String dialect, final String sql) {
        return "{\"line\":\"statement\",\"id\":\"" + id + "\",\"sql\":\"" + sql + "\",\"dialect\":\"" + dialect
                + "\",\"placeholders\":[\"param\"],\"caller\":\"com.example.BookDao.find(BookDao.java:9)\"}";
    }

    // The record of a start's SQL beside its report, as the agent writes it
    private static File record(final File report) throws IOException {
        final File record = SchemaRound.recordOf(report);
        Files.createDirectories(record.getParentFile().toPath());
        Files.write(record.toPath(), Arrays.asList(statement("a", "mysql", "SELECT * FROM book_info WHERE book_id = ?"),
                "{\"line\":\"column\",\"id\":\"a\",\"column\":\"title\",\"read_as\":\"getString\"}",
                statement("b", "mysql", "INSERT INTO book_info VALUES(NULL, ?)"),
                statement("c", "postgresql", "SELECT x FROM elsewhere")), StandardCharsets.UTF_8);
        return record;
    }

    @Test
    void writesTheInferredSchemaWithARowATableUntilNothingIsNew(@TempDir final Path root) throws IOException {
        final File report = root.resolve("build/local-start/calls.jsonl").toFile();
        final File record = record(report);
        final SchemaFiles files = new SchemaFiles(root.toFile(), report.getParentFile());
        final SchemaRound round = SchemaRound.builder().systems(Collections.singletonList(BOOKS)).files(files)
                .record(record).build();
        final List<String> first = round.build(READY);
        final String written = new String(Files.readAllBytes(files.inferred(BOOKS).toPath()), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(first).containsExactly("books: 1 tables, 2 columns, 1 with a type to choose, in "
                        + files.inferred(BOOKS)),
                () -> assertThat(record.getName()).isEqualTo("calls-sql.jsonl"),
                () -> assertThat(written).startsWith("-- airgap-schema: dialect=mysql\n")
                        .contains("CREATE TABLE book_info (\n    book_id bigint AUTO_INCREMENT,")
                        .contains("INSERT INTO book_info (title) VALUES ('airgap');\n").doesNotContain("elsewhere"),
                () -> assertThat(round.build(READY)).isEmpty(),
                () -> assertThat(files.infers(BOOKS)).isTrue(),
                () -> assertThat(files.of(ExternalSystem.builder().id("books").build())).isNull());
    }

    @Test
    void makesTheSchemaTheProjectKeepsAndInfersNone(@TempDir final Path root) throws IOException {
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
}
