package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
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

// With Gradle the class and its properties are generated into build/generated/airgap/characterization-tests, and
// nothing is written once they are adopted into src/characterization-tests. With Maven they go into src/test with
// automatic set to apply, with the test dependencies added to the build file; otherwise into the loop's folder. A start
// with no main class writes nothing.
class ForTestingTest {

    private static final String SETTINGS = "{\"systems\": [{\"id\": \"orders\", \"addresses\":"
            + " [\"jdbc:postgresql://db.example.invalid:5432/orders\"], \"approach\": \"h2-in-dialect\"}]}";

    private static ForTesting.ForTestingBuilder forTesting(final File root, final List<String> command)
            throws IOException {
        return ForTesting.builder().settings(LocalStartSettings.parse(SETTINGS, root)).root(root).project(root)
                .folder(new File(root, "build/airgap-local-start")).command(command)
                .inProcess((ignoredSystem, ignoredNames) -> Collections.emptyMap());
    }

    private static List<String> written(final File root, final boolean apply) throws IOException {
        TextFiles.write(new File(root, "build/resources/main/application.properties"),
                "spring.datasource.url=jdbc:postgresql://db.example.invalid:5432/orders\n");
        return forTesting(root, Arrays.asList("java", "-cp", new File(root, "build/resources/main").getPath(),
                "org.example.ShopApplication")).apply(apply).build().write();
    }

    @Test
    void generatesTheClassAndItsPropertiesForThePluginsSourceSetAndNothingOnceAdopted(@TempDir final Path folder)
            throws IOException {
        final File root = folder.toFile();
        final List<String> rows = written(root, false);
        final File generated = new File(root, ForTesting.GENERATED);
        final String properties = TextFiles.read(new File(generated, "resources/airgap-for-testing.properties"));
        TextFiles.write(new File(root, ForTesting.ADOPTED + "/java/Kept.java"), "class Kept {}\n");
        assertAll(
                () -> assertThat(rows).hasSize(7).allMatch(row -> row.startsWith("[+] ")),
                () -> assertThat(TextFiles.read(new File(generated, ForTesting.DEPENDENCIES)))
                        .contains("airgap-stand-ins", "com.h2database:h2:"),
                () -> assertThat(new File(generated, "java/org/example/ShopApplicationForTesting.java")).isFile(),
                () -> assertThat(properties).contains("spring.datasource.url=jdbc:airgap:postgresql:orders\n",
                        DriverSettings.DRIVER),
                () -> assertThat(written(root, false)).singleElement().asString().startsWith("[=] ")
                        .contains(ForTesting.ADOPTED));
    }

    @Test
    void keepsWritingTheAdoptedComponentsStubsFromItsProceduresAndLeavesItsKeptSchema(@TempDir final Path folder)
            throws IOException {
        final File root = folder.toFile();
        final File fixtures = new File(root, ForTesting.ADOPTED + "/resources/airgap/orders");
        TextFiles.write(new File(fixtures, "procedures/total.json"), "{\"procedure\": \"orders.total\","
                + " \"parameters\": [], \"cases\": [{\"answers\": [{\"error\": {\"code\": 1, \"message\":"
                + " \"none\"}}]}]}");
        TextFiles.write(new File(fixtures, "changelog.sql"), Fixtures.KEPT_HEADER + "CREATE TABLE t (id INT);\n");
        final List<String> rows = written(root, false);
        assertAll(
                () -> assertThat(rows).hasSize(3),
                () -> assertThat(rows.get(1)).isEqualTo("[+] a database's procedure stubs: orders/stubs.txt"),
                () -> assertThat(rows.get(2)).isEqualTo("[=] a database's schema and rows: orders/changelog.sql, the"
                        + " schema the project keeps"),
                () -> assertThat(new File(fixtures, "stubs.txt")).content().contains("orders.total"));
    }

    @Test
    void writesIntoMavensTestSourcesWhenApplyingWithTheDependenciesInItsBuildFile(@TempDir final Path folder)
            throws IOException {
        final File root = folder.toFile();
        TextFiles.write(new File(root, "pom.xml"), "<project>\n  <dependencies>\n  </dependencies>\n</project>\n");
        final List<String> rows = written(root, true);
        assertAll(
                () -> assertThat(rows).hasSize(7),
                () -> assertThat(TextFiles.read(new File(root, "pom.xml"))).contains("airgap-stand-ins"),
                () -> assertThat(new File(root, "src/test/java/org/example/ShopApplicationForTesting.java")).isFile(),
                () -> assertThat(new File(root, "src/test/resources/airgap-for-testing.properties")).isFile());
    }

    @Test
    void writesIntoTheLoopsFolderUnlessApplyingAndNothingWithNoMainClass(@TempDir final Path folder)
            throws IOException {
        final File root = folder.toFile();
        TextFiles.write(new File(root, "pom.xml"), "<project>\n  <dependencies>\n  </dependencies>\n</project>\n");
        TextFiles.write(new File(root, "src/main/resources/application.properties"), "a=b\n");
        final List<String> proposed = forTesting(root, Arrays.asList("java", "-cp", "x", "org.example.App"))
                .apply(false).build().write();
        final List<String> none = forTesting(root, Arrays.asList("java", "-jar", "app.jar")).build().write();
        assertAll(
                () -> assertThat(proposed.get(0)).isEqualTo("[+] the application for testing: AppForTesting.java"),
                () -> assertThat(new File(root, "build/airgap-local-start/for-testing/src/test/java/org/example"
                        + "/AppForTesting.java")).isFile(),
                () -> assertThat(none).singleElement().asString().startsWith("[-] no component"));
    }
}
