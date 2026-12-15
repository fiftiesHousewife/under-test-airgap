package io.github.fiftieshousewife.airgap.dialects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// No statement a project's rules, a schema file or the statement check gives a stand-in may run code, read or write
// files, or reach a URL: the check runs H2 without the agent. A function of a class's method is allowed, but not of the
// JDK's ways to start programs or reach files; one written as Java source only in a project's own pack.
class RefusalsTest {

    @Test
    void refusesEveryWayToRunCodeOrReachFilesAndUrls() {
        assertAll(
                () -> assertThat(Refusals.anywhere("RUNSCRIPT FROM 'http://example.invalid/x.sql'")).isNotNull(),
                () -> assertThat(Refusals.anywhere("CREATE LINKED TABLE t('', 'jdbc:x', '', '', 'y')")).isNotNull(),
                () -> assertThat(Refusals.anywhere("SELECT FILE_READ('/etc/passwd')")).isNotNull(),
                () -> assertThat(Refusals.anywhere("SELECT * FROM CSVREAD('a.csv')")).isNotNull(),
                () -> assertThat(Refusals.anywhere("SCRIPT TO 'dump.sql'")).isNotNull(),
                () -> assertThat(Refusals.anywhere("CREATE TRIGGER t BEFORE INSERT ON x AS 'org.Trig'")).isNotNull(),
                () -> assertThat(Refusals.anywhere("CREATE ALIAS SHELL FOR 'java.lang.Runtime.exec'")).isNotNull(),
                () -> assertThat(Refusals.anywhere("CREATE ALIAS F AS $$ String f() { return \"\"; } $$"))
                        .isNotNull(),
                () -> assertThat(Refusals.inAPack("CREATE ALIAS F AS $$ String f() { return \"\"; } $$")).isNull(),
                () -> assertThat(Refusals.anywhere("CREATE ALIAS U FOR 'java.util.UUID.randomUUID'")).isNull(),
                () -> assertThat(Refusals.anywhere("SELECT script_name FROM scripts WHERE id = ?")).isNull());
    }

    @Test
    void refusesAProjectRuleOrSchemaThatWould(@TempDir final Path folder) throws IOException {
        final Path rules = Files.createDirectories(folder.resolve("rules"));
        Files.write(rules.resolve("pack.sql"), Collections.singletonList("CREATE ALIAS RUN FOR"
                + " 'java.lang.ProcessBuilder.start'\n/"), StandardCharsets.UTF_8);
        final Path schema = folder.resolve("schema.sql");
        Files.write(schema, Collections.singletonList("RUNSCRIPT FROM 'other.sql';"), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThatThrownBy(() -> Dialect.named("postgresql", rules.toFile()))
                        .isInstanceOf(IOException.class).hasMessageContaining("no stand-in runs"),
                () -> assertThatThrownBy(() -> Dialect.named("postgresql", null).withSchema(schema.toFile()))
                        .isInstanceOf(IOException.class).hasMessageContaining("schema.sql"));
    }
}
