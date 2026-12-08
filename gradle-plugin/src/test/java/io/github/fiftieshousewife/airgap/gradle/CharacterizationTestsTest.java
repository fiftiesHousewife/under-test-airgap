package io.github.fiftieshousewife.airgap.gradle;

import static io.github.fiftieshousewife.airgap.gradle.CharacterizationTests.ADOPTED;
import static io.github.fiftieshousewife.airgap.gradle.CharacterizationTests.ADOPT_TASK;
import static io.github.fiftieshousewife.airgap.gradle.CharacterizationTests.GENERATED;
import static io.github.fiftieshousewife.airgap.gradle.CharacterizationTests.SOURCE_SET;
import static io.github.fiftieshousewife.airgap.gradle.CharacterizationTests.TEST_TASK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import org.gradle.api.JavaVersion;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.testing.AbstractTestTask;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The component written for testing is a source set of its own, characterizationTests, read from the generated folder
// until it is adopted into src/characterization-tests; characterizationTest runs it with the database redirects copied
// beside its report; airgapAdoptCharacterizationTests copies it, never over a file already there; and RestAssured is
// the one the build's Groovy and Java run.
class CharacterizationTestsTest {

    @TempDir
    Path folder;

    private Project project;

    @BeforeEach
    void applyThePlugin() {
        project = ProjectBuilder.builder().withProjectDir(folder.toFile()).build();
        project.getPluginManager().apply("java");
        project.getPluginManager().apply(AirgapPlugin.class);
    }

    private SourceSet sourceSet(final String name) {
        return project.getExtensions().getByType(SourceSetContainer.class).getByName(name);
    }

    private Path write(final String path, final String text) throws IOException {
        final Path file = folder.resolve(path);
        Files.createDirectories(Objects.requireNonNull(file.getParent(), "the file's folder"));
        return Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void readsTheGeneratedFolderUntilTheTestsAreAdopted() throws IOException {
        final Set<File> generated = sourceSet(SOURCE_SET).getJava().getSrcDirs();
        Files.createDirectories(folder.resolve(ADOPTED));
        final Set<File> adopted = sourceSet(SOURCE_SET).getJava().getSrcDirs();
        final Path real = folder.toRealPath();
        assertAll(
                () -> assertThat(generated).contains(real.resolve(GENERATED + "/java").toFile()),
                () -> assertThat(adopted).contains(real.resolve(ADOPTED + "/java").toFile())
                        .doesNotContain(real.resolve(GENERATED + "/java").toFile()),
                () -> assertThat(project.getTasks().getByName(TEST_TASK)).isInstanceOf(AbstractTestTask.class),
                () -> assertThat(project.getTasks().getByName(ADOPT_TASK).getGroup()).isEqualTo("verification"));
    }

    @Test
    void characterizationTestPassesWithNoTestsBeforeTheExplorerWritesAny() {
        final AbstractTestTask test = (AbstractTestTask) project.getTasks().getByName(TEST_TASK);
        assertThat(test.getFailOnNoDiscoveredTests().get()).isFalse();
    }

    @Test
    void adoptsEachGeneratedFileWithItsPathsMovedAndNeverOverAFileThere() throws IOException {
        write(GENERATED + "/resources/airgap-for-testing.properties",
                "url=jdbc:airgap:postgresql:db;stubs=" + GENERATED + "/resources/stubs.txt\n");
        write(GENERATED + "/java/A.java", "class A {}\n");
        write(ADOPTED + "/java/A.java", "class A { int kept; }\n");
        new AdoptTests(folder.resolve(GENERATED).toFile(), folder.resolve(ADOPTED).toFile())
                .execute(project.getTasks().getByName(ADOPT_TASK));
        assertAll(
                () -> assertThat(folder.resolve(ADOPTED + "/resources/airgap-for-testing.properties"))
                        .content().contains("stubs=" + ADOPTED + "/resources/stubs.txt"),
                () -> assertThat(folder.resolve(ADOPTED + "/java/A.java")).content().contains("kept"));
    }

    @Test
    void refusesToAdoptWhenNothingWasGenerated() {
        final AdoptTests adopt = new AdoptTests(folder.resolve(GENERATED).toFile(), folder.resolve(ADOPTED).toFile());
        assertThatThrownBy(() -> adopt.execute(project.getTasks().getByName(ADOPT_TASK)))
                .hasMessageContaining("run airgapLocalStart first");
    }

    @Test
    void copiesTheRedirectsAndTheFilesTheyNameBesideTheReport() throws IOException {
        final Path resources = folder.resolve("resources");
        write("resources/" + CopyRedirects.FILE,
                "db.airgap.invalid 5432 postgresql testing/db.sql stubs=testing/s.txt\n");
        write("testing/db.sql", "CREATE TABLE t (id INT);\n");
        write("testing/s.txt", "stub\n");
        final Task test = project.getTasks().getByName(TEST_TASK);
        new CopyRedirects(folder.toFile(), resources.toFile()).execute(test);
        final Path report = folder.toRealPath().resolve("build/airgap/" + TEST_TASK);
        assertThat(report.resolve("jdbc-redirects.txt")).content().isEqualTo("db.airgap.invalid 5432 postgresql "
                + report.resolve("db.sql").toAbsolutePath() + " stubs=" + report.resolve("s.txt").toAbsolutePath()
                + "\n");
    }

    @Test
    void keepsADatabasesNameAndStubsOnTheClassPathAsTheyAre() throws IOException {
        final String line = "db.airgap.invalid 5432 postgresql database=db stubs=classpath:airgap/db/stubs.txt\n";
        write("resources/" + CopyRedirects.FILE, line);
        final Task test = project.getTasks().getByName(TEST_TASK);
        new CopyRedirects(folder.toFile(), folder.resolve("resources").toFile()).execute(test);
        assertThat(folder.toRealPath().resolve("build/airgap/" + TEST_TASK + "/jdbc-redirects.txt"))
                .content().isEqualTo(line);
    }

    @Test
    void choosesTheRestAssuredTheTestsJavaRunsWhenTheBuildPinsNoGroovy() {
        final Properties table = new Properties();
        table.setProperty("restassured", "ra:ra:4-default");
        table.setProperty("restassured.groovy5", "ra:ra:7 17");
        table.setProperty("restassured.groovy4", "ra:ra:5 8");
        final JavaPluginExtension java = project.getExtensions().getByType(JavaPluginExtension.class);
        java.setTargetCompatibility(JavaVersion.VERSION_1_8);
        final String onJava8 = RestAssuredChoice.of(project, sourceSet("main"), table);
        java.setTargetCompatibility(JavaVersion.VERSION_17);
        assertAll(
                () -> assertThat(onJava8).isEqualTo("ra:ra:5"),
                () -> assertThat(RestAssuredChoice.of(project, sourceSet("main"), table)).isEqualTo("ra:ra:7"));
    }

    @Test
    void choosesTheRestAssuredOnTheGroovyTheBuildPins() {
        final Properties table = new Properties();
        table.setProperty("restassured.groovy5", "ra:ra:7 17");
        table.setProperty("restassured.groovy4", "ra:ra:5 8");
        project.getConfigurations().getByName("runtimeClasspath").getResolutionStrategy()
                .force("org.apache.groovy:groovy:4.0.22");
        assertThat(RestAssuredChoice.of(project, sourceSet("main"), table)).isEqualTo("ra:ra:5");
    }
}
