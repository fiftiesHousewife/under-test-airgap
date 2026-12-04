package io.github.fiftieshousewife.airgap.localstart.classpath;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The loop reads each web app kept in the project, a folder holding WEB-INF/web.xml, as Maven's src/main/webapp is or a
// server's admin app in the home it is started from; never one in build output. Found by the Openfire trial, whose
// admin pages are compiled ahead of time, so only its admin app's descriptor names the pages no other page links to.
class WebAppsTest {

    @Test
    void findsTheWebAppsKeptInTheProjectButNotBuildOutput(@TempDir final Path root) throws IOException {
        descriptor(root.resolve("src/main/webapp"));
        descriptor(root.resolve("home/plugins/admin/webapp"));
        descriptor(root.resolve("build/exploded"));
        assertThat(Places.of(Collections.singletonList("java"), root.toFile())).containsExactlyInAnyOrder(
                root.resolve("src/main/webapp").toFile(), root.resolve("home/plugins/admin/webapp").toFile());
    }

    private static void descriptor(final Path webApp) throws IOException {
        Files.createDirectories(webApp.resolve("WEB-INF"));
        Files.write(webApp.resolve("WEB-INF/web.xml"), "<web-app/>".getBytes(StandardCharsets.UTF_8));
    }
}
