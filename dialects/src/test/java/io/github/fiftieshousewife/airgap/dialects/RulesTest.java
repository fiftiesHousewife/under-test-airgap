package io.github.fiftieshousewife.airgap.dialects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A dialect's rules are read from its files: a rule a line, comments and other lines left out; a rule after an error
 * kept apart; the project's own rules after the built-in ones; and only dialects this module has.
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
}
