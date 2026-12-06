package io.github.fiftieshousewife.airgap.localstart.h2check;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.StatementChecks;
import io.github.fiftieshousewife.airgap.localstart.schemas.check.Verdicts;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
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

// After an attempt, the SQL recorded for each database H2 stands in for in its dialect, whose schema the loop doesn't
// infer, is checked: from the project's kept schema, copied to the loop's folder, or from nothing, the application's
// own migrations making the schema as their statements are run again. A system with nothing recorded in its dialect,
// or on another approach, isn't checked. The verdicts go into h2-compatibility.json.
class OwnSchemaChecksTest {

    private static final ExternalSystem LEDGER = system("ledger");
    private static final ExternalSystem ORDERS = system("orders");

    private static ExternalSystem system(final String id) {
        return ExternalSystem.builder().id(id).approach("h2-in-dialect")
                .addresses(Collections.singletonList("jdbc:postgresql://" + id + ".example.invalid:5432/" + id))
                .build();
    }

    // The check, as H2 would answer, saying in its message which schema it was given
    private static StatementChecks checks(final Path root) {
        return StatementChecks.builder().root(root.toFile()).timeLimitSeconds(30).command(Arrays.asList("sh", "-c",
                "printf '2.5.252\\na\\t0\\t\\nb\\t42102\\tfrom %s\\n' \"$(basename \"$3\")\" > \"$5\"", "check"))
                .build();
    }

    private static List<String> run(final Path root, final List<ExternalSystem> systems) throws IOException,
            InterruptedException {
        final File folder = root.resolve("build/local-start").toFile();
        final File record = new File(folder, "calls-sql.jsonl");
        Files.createDirectories(folder.toPath());
        Files.write(record.toPath(), Arrays.asList(statement("a", "CREATE TABLE ledger (id BIGINT)"),
                statement("b", "SELECT id FROM ledger WHERE id = ?")), StandardCharsets.UTF_8);
        return OwnSchemaChecks.builder().checks(checks(root)).files(new SchemaFiles(root.toFile(), folder))
                .verdicts(new Verdicts(folder)).record(record).build().run(systems);
    }

    private static String statement(final String id, final String sql) {
        return "{\"line\":\"statement\",\"id\":\"" + id + "\",\"sql\":\"" + sql + "\",\"dialect\":\"postgresql\","
                + "\"placeholders\":[\"param\"],\"caller\":\"com.example.Ledger.find(Ledger.java:9)\"}";
    }

    @Test
    void checksFromAKeptSchemaOrFromWhatTheApplicationsOwnStatementsMake(@TempDir final Path root)
            throws IOException, InterruptedException {
        Files.createDirectories(root.resolve(SchemaFiles.KEPT));
        Files.write(root.resolve(SchemaFiles.KEPT).resolve("orders.sql"), "CREATE TABLE orders (id BIGINT);\n"
                .getBytes(StandardCharsets.UTF_8));
        final List<String> said = run(root, Arrays.asList(LEDGER, ORDERS,
                LEDGER.toBuilder().id("elsewhere").approach("recorded-responses").build()));
        final String verdicts = new String(Files.readAllBytes(root.resolve("build/local-start")
                .resolve(Verdicts.FILE)), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(said).hasSize(2),
                () -> assertThat(said.get(0)).startsWith("ledger: checked against the schema its own statements make;"
                        + " 1 of 2 statements compile in H2")
                        .contains("rejected: com.example.Ledger.find(Ledger.java:9): from -"),
                () -> assertThat(said.get(1)).startsWith("orders: checked against ").contains("from orders.sql"),
                () -> assertThat(root.resolve("build/local-start/checks/orders.sql")).hasContent(
                        "CREATE TABLE orders (id BIGINT);"),
                () -> assertThat(verdicts).contains("\"ledger\"", "\"orders\""));
    }

    @Test
    void checksNothingWithNoStatementInTheSystemsDialect(@TempDir final Path root) throws IOException,
            InterruptedException {
        assertThat(run(root, Collections.singletonList(LEDGER.toBuilder().addresses(Collections.singletonList(
                "jdbc:mysql://ledger.example.invalid:3306/ledger")).build()))).isEmpty();
    }
}
