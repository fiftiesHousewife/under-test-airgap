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

// A kept schema's statements end with ; or with a line holding only go, as Sybase's and SQL Server's scripts end
// them; text no ending ends is refused, never dropped. Found by the Openfire trial, whose Sybase script ends none of
// its statements, and was read as no statements at all.
class RuleFilesSchemaTest {

    @TempDir
    Path folder;

    private Path file(final String name, final String text) throws IOException {
        return Files.write(folder.resolve(name), text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void endsStatementsWithASemicolonOrAGoLine() throws IOException {
        final Path mixed = file("mixed.sql", "CREATE TABLE a (id INT); -- the first\n"
                + "CREATE TABLE b (\n  id INT\n)\ngo\n  GO  \nINSERT INTO b VALUES (1)\ngo\n");
        final Path unended = file("unended.sql", "CREATE TABLE a (id INT);\nCREATE TABLE b (id INT)\n");
        assertAll(
                () -> assertThat(RuleFiles.schema(mixed.toFile())).containsExactly("CREATE TABLE a (id INT)",
                        "CREATE TABLE b (\n  id INT\n)", "INSERT INTO b VALUES (1)"),
                () -> assertThatThrownBy(() -> RuleFiles.schema(unended.toFile())).isInstanceOf(IOException.class)
                        .hasMessageContaining("no ; or go line ends"),
                () -> assertThat(RuleFiles.schema(file("blank.sql", "\n-- only a comment\n").toFile())).isEmpty());
    }
}
