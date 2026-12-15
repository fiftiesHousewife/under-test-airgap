package io.github.fiftieshousewife.airgap.localstart.classpath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The loop reads each web app kept in the project, a folder holding WEB-INF/web.xml, such as Maven's src/main/webapp or
// one in another folder of the project, to a depth of eight; never one in build output or source control below the
// root, even when the root's own folder has such a name.
class WebAppsTest {

    @Test
    void findsTheWebAppsKeptInTheProjectButNotBuildOutput(@TempDir final Path root) throws IOException {
        descriptor(root.resolve("src/main/webapp"));
        descriptor(root.resolve("console/webapp"));
        descriptor(root.resolve("build/exploded"));
        descriptor(root.resolve(".git/webapp"));
        descriptor(root.resolve("a/b/c/d/e/f/g/h/webapp"));
        final Path build = Files.createDirectories(root.resolve("elsewhere/build"));
        descriptor(build.resolve("src/main/webapp"));
        assertAll(
                () -> assertThat(Places.of(Collections.singletonList("java"), root.toFile())).containsExactlyInAnyOrder(
                        root.resolve("src/main/webapp").toFile(), root.resolve("console/webapp").toFile()),
                () -> assertThat(Places.of(Collections.singletonList("java"), build.toFile()))
                        .contains(build.resolve("src/main/webapp").toFile()));
    }

    private static void descriptor(final Path webApp) throws IOException {
        Files.createDirectories(webApp.resolve("WEB-INF"));
        Files.write(webApp.resolve("WEB-INF/web.xml"), "<web-app/>".getBytes(StandardCharsets.UTF_8));
    }
}
