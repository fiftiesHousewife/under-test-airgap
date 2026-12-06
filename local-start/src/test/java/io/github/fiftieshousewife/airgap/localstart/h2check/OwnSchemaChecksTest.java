package io.github.fiftieshousewife.airgap.localstart.h2check;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.Verdicts;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// After an attempt, the SQL recorded for each database H2 stands in for in its dialect, whose schema the loop doesn't
// infer, is judged by the run itself: a statement H2 rejected when it was sent is rejected, with its code; one that
// failed only when run, for a value, compiled, as did every other. The schema named is the kept one, or the record for
// one the application's own statements made. A system with nothing recorded in its dialect, or on another approach,
// isn't judged. H2's version comes from its jar's name.
class OwnSchemaChecksTest {

    private static final ExternalSystem LEDGER = system("ledger");

    private static ExternalSystem system(final String id) {
        return ExternalSystem.builder().id(id).approach("h2-in-dialect")
                .addresses(Collections.singletonList("jdbc:postgresql://" + id + ".example.invalid:5432/" + id))
                .build();
    }

    private static List<String> run(final Path root, final List<ExternalSystem> systems) throws IOException {
        final File folder = root.resolve("build/local-start").toFile();
        final File record = new File(folder, "calls-sql.jsonl");
        Files.createDirectories(folder.toPath());
        Files.write(record.toPath(), Arrays.asList(statement("a", "CREATE TABLE ledger (id BIGINT)"),
                statement("b", "SELECT id FROM journal WHERE id = ?"), outcome("rejected", "b", 42_102),
                statement("c", "INSERT INTO ledger VALUES (?)"), outcome("failed", "c", 22_018)),
                StandardCharsets.UTF_8);
        return OwnSchemaChecks.builder().h2("2.5.252").files(new SchemaFiles(root.toFile(), folder))
                .verdicts(new Verdicts(folder)).record(record).build().run(systems);
    }

    private static String statement(final String id, final String sql) {
        final Map<String, Object> line = line("statement", id);
        line.put("sql", sql);
        line.put("dialect", "postgresql");
        line.put("placeholders", Collections.singletonList("param"));
        line.put("caller", "com.example.Ledger.find(Ledger.java:9)");
        return JsonWriting.of(line);
    }

    private static String outcome(final String kind, final String id, final int code) {
        final Map<String, Object> line = line(kind, id);
        line.put("code", code);
        return JsonWriting.of(line);
    }

    private static Map<String, Object> line(final String kind, final String id) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("line", kind);
        line.put("id", id);
        return line;
    }

    private static String verdicts(final Path root) throws IOException {
        return new String(Files.readAllBytes(root.resolve("build/local-start").resolve(Verdicts.FILE)),
                StandardCharsets.UTF_8);
    }

    @Test
    void judgesEachStatementByWhetherH2RejectedItWhenSent(@TempDir final Path root) throws IOException {
        final List<String> said = run(root, Arrays.asList(LEDGER,
                LEDGER.toBuilder().id("elsewhere").approach("recorded-responses").build()));
        final String verdicts = verdicts(root);
        assertAll(
                () -> assertThat(said).singleElement().asString().startsWith("ledger: judged by the run, against the"
                        + " schema its own statements made; 2 of 3 statements compile in H2")
                        .contains("rejected: com.example.Ledger.find(Ledger.java:9): " + OwnSchemaChecks.REJECTED),
                () -> assertThat(verdicts).contains("\"h2\":\"2.5.252\"", "calls-sql.jsonl", "\"code\":42102")
                        .doesNotContain("22018"));
    }

    @Test
    void namesTheKeptSchema(@TempDir final Path root) throws IOException {
        Files.createDirectories(root.resolve(SchemaFiles.KEPT));
        Files.write(root.resolve(SchemaFiles.KEPT).resolve("ledger.sql"), "CREATE TABLE ledger (id BIGINT);\n"
                .getBytes(StandardCharsets.UTF_8));
        final List<String> said = run(root, Collections.singletonList(LEDGER));
        assertAll(
                () -> assertThat(said).singleElement().asString().contains("against ").contains("ledger.sql"),
                () -> assertThat(verdicts(root)).contains("ledger.sql"));
    }

    @Test
    void judgesNothingWithNoStatementInTheSystemsDialectAndReadsH2sVersionFromItsJar(@TempDir final Path root)
            throws IOException {
        final List<String> said = run(root, Collections.singletonList(LEDGER.toBuilder().addresses(
                Collections.singletonList("jdbc:mysql://ledger.example.invalid:3306/ledger")).build()));
        assertAll(
                () -> assertThat(said).isEmpty(),
                () -> assertThat(H2Checks.versionIn("h2-2.5.252.jar")).isEqualTo("2.5.252"),
                () -> assertThat(H2Checks.versionIn("airgap-agent.jar")).isEmpty());
    }
}
