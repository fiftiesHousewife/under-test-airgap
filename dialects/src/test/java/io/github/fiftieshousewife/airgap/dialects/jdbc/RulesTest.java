package io.github.fiftieshousewife.airgap.dialects.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.Rule;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A dialect's rules are read from its files: a rule a line, comments and other lines left out; a rule after an error
 * kept apart; the project's own rules after the built-in ones; only dialects this module has; and a database's schema
 * made after the pack, its comments left out.
 */
class RulesTest {

    @TempDir
    Path project;

    @Test
    void readsARuleALineAndLowersWhatItIsAsked() {
        final Rule always = Rule.parse("(?i)\\bdrop\\s+(\\w+) => DROP {lower $1}");
        final Rule afterError = Rule.parse("[on 90110] = 'x' => = 1");
        assertAll(
                () -> assertThat(Rule.parse("# a comment => no")).isNull(),
                () -> assertThat(Rule.parse("no arrow here")).isNull(),
                () -> assertThat(always.applyTo("drop TABLE_A; drop B")).isEqualTo("DROP table_a; DROP b"),
                () -> assertThat(always.getOnError()).isZero(),
                () -> assertThat(afterError.getOnError()).isEqualTo(90110),
                () -> assertThat(afterError.applyTo("a = 'x'")).isEqualTo("a = 1"));
    }

    @Test
    void addsTheProjectsOwnRulesAfterTheBuiltInOnes() throws IOException {
        Files.write(project.resolve("rewrites.txt"), "\\bmy_fn\\b => their_fn\n".getBytes(StandardCharsets.UTF_8));
        Files.write(project.resolve("skips.txt"), "# accepted\n^DO \\$\\$\n".getBytes(StandardCharsets.UTF_8));
        Files.write(project.resolve("pack.sql"), "CREATE ALIAS X FOR 'java.lang.Math.abs'\n/\n"
                .getBytes(StandardCharsets.UTF_8));
        final Dialect builtIn = Dialect.named("postgresql", null);
        final Dialect withProject = Dialect.named("postgresql", project.toFile());
        assertAll(
                () -> assertThat(withProject.getRules()).hasSize(builtIn.getRules().size() + 1),
                () -> assertThat(withProject.getSkips()).hasSize(builtIn.getSkips().size() + 1),
                () -> assertThat(withProject.getPack()).hasSize(builtIn.getPack().size() + 1),
                () -> assertThat(withProject.getProduct()).isEqualTo("PostgreSQL"),
                () -> assertThat(withProject.urlFor("orders")).startsWith("jdbc:h2:mem:orders;MODE=PostgreSQL"));
    }

    @Test
    void knowsOnlyTheDialectsItHas() {
        assertAll(
                () -> assertThatThrownBy(() -> Dialect.named("oracle", null)).isInstanceOf(IOException.class)
                        .hasMessageContaining("no dialect named oracle"),
                () -> assertThatThrownBy(() -> Dialect.named("../postgresql", null)).isInstanceOf(IOException.class)
                        .hasMessageContaining("not a dialect's name"));
    }

    @Test
    void makesADatabasesSchemaAfterThePack() throws Exception {
        final Path schema = project.resolve("orders.sql");
        Files.write(schema, ("-- airgap-schema: dialect=mysql\nCREATE TABLE orders (\n    id bigint AUTO_INCREMENT,"
                + " -- key; seen twice\n    note varchar(255) -- getString; setString\n);\nINSERT INTO orders (note)"
                + " VALUES ('airgap');\n").getBytes(StandardCharsets.UTF_8));
        final Dialect dialect = Dialect.named("mysql", null);
        final int packed = dialect.getPack().size();
        dialect.withSchema(schema.toFile()).withSchema(project.resolve("none.sql").toFile()).withSchema(null);
        final Connection connection = (Connection) new H2StandIns(getClass().getClassLoader(),
                dialect).connect("schema_test", new Properties());
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT id, note FROM orders")) {
            assertAll(
                    () -> assertThat(dialect.getPack()).hasSize(packed + 2),
                    () -> assertThat(dialect.getPack().get(packed)).isEqualTo("CREATE TABLE orders (\n    id bigint"
                            + " AUTO_INCREMENT,\n    note varchar(255)\n)"),
                    () -> assertThat(rows.next()).isTrue(),
                    () -> assertThat(rows.getString("note")).isEqualTo("airgap"));
        }
    }
}
