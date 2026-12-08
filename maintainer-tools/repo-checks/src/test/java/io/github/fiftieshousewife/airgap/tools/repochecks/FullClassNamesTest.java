package io.github.fiftieshousewife.airgap.tools.repochecks;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FullClassNamesTest {

    @TempDir
    Path root;

    private Path write(final String name, final String text) throws IOException {
        final Path file = root.resolve("module/src/test/java/" + name);
        Files.createDirectories(Objects.requireNonNull(file.getParent(), "the file's folder"));
        return Files.writeString(file, text);
    }

    @Test
    void namesAFullNameAnImportWouldDoForButNotOneThatClashesInCodeOrIsInAStringOrComment() throws IOException {
        write("Clash.java", "import org.gradle.api.tasks.testing.Test;\nclass Clash {\n"
                + "    @org.junit.jupiter.api.Test\n    void t() {\n"
                + "        String s = \"java.util.List\"; // java.util.Map\n    }\n}\n");
        final Path plain = write("Plain.java", "class Plain {\n    String other = \"java.awt.List\";\n"
                + "    java.util.List<String> names;\n}\n");

        assertThat(new FullClassNames().check(new RepoFiles(root))).containsExactly(
                new Problem(plain, "line 3 names java.util.List in full; import it"));
    }
}
