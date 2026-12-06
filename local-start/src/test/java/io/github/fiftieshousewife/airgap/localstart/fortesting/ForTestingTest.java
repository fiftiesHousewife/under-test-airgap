package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// With automatic set to apply, the class and its properties go into the project's src/test; otherwise into the loop's
// folder. A start with no main class writes nothing.
class ForTestingTest {

    private static final String SETTINGS = "{\"systems\": [{\"id\": \"orders\", \"addresses\":"
            + " [\"jdbc:postgresql://db.example.invalid:5432/orders\"], \"approach\": \"h2-in-dialect\"}]}";

    private static ForTesting.ForTestingBuilder forTesting(final File root, final List<String> command)
            throws IOException {
        return ForTesting.builder().settings(LocalStartSettings.parse(SETTINGS, root)).root(root).project(root)
                .folder(new File(root, "build/airgap-local-start")).command(command)
                .inProcess((system, names) -> Collections.emptyMap());
    }

    @Test
    void writesTheClassAndItsPropertiesIntoTheProject(@TempDir final Path folder) throws IOException {
        final File root = folder.toFile();
        TextFiles.write(new File(root, "build/resources/main/application.properties"),
                "spring.datasource.url=jdbc:postgresql://db.example.invalid:5432/orders\n");
        TextFiles.write(new File(root, "build.gradle"), "plugins { id 'java' }\n");
        final List<String> rows = forTesting(root, Arrays.asList("java", "-cp",
                new File(root, "build/resources/main").getPath(), "org.example.ShopApplication")).apply(true).build()
                .write();
        final File properties = new File(root, "src/test/resources/airgap-for-testing.properties");
        assertAll(
                () -> assertThat(rows).hasSize(3).allMatch(row -> row.startsWith("[+] ")),
                () -> assertThat(TextFiles.read(new File(root, "build.gradle")))
                        .contains("testImplementation(\"io.github.fiftieshousewife.airgap:airgap-stand-ins:"),
                () -> assertThat(new File(root, "src/test/java/org/example/ShopApplicationForTesting.java")).isFile(),
                () -> assertThat(TextFiles.read(properties)).contains(
                        "spring.datasource.url=jdbc:airgap:postgresql:orders\n", DriverSettings.DRIVER));
    }

    @Test
    void writesIntoTheLoopsFolderUnlessApplyingAndNothingWithNoMainClass(@TempDir final Path folder)
            throws IOException {
        final File root = folder.toFile();
        TextFiles.write(new File(root, "src/main/resources/application.properties"), "a=b\n");
        final List<String> proposed = forTesting(root, Arrays.asList("java", "-cp", "x", "org.example.App"))
                .apply(false).build().write();
        final List<String> none = forTesting(root, Arrays.asList("java", "-jar", "app.jar")).build().write();
        assertAll(
                () -> assertThat(proposed.get(0)).contains("build/airgap-local-start/for-testing/src/test/java"),
                () -> assertThat(none).singleElement().asString().startsWith("[-] no component"));
    }
}
