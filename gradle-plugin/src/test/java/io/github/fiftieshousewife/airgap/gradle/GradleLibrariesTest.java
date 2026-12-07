package io.github.fiftieshousewife.airgap.gradle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import org.gradle.api.Project;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// What a stand-in database server runs on is fetched from the project's own repositories, here a folder, and what
// can't be fetched is said, with the coordinates asked for.
class GradleLibrariesTest {

    private static final String LIBRARY = "org.example:server-lib:1.0";

    @TempDir
    Path folder;

    private Project projectWithRepository() throws IOException {
        final Path version = folder.resolve("repo/org/example/server-lib/1.0");
        Files.createDirectories(version);
        Files.write(version.resolve("server-lib-1.0.pom"), ("<project><modelVersion>4.0.0</modelVersion>"
                + "<groupId>org.example</groupId><artifactId>server-lib</artifactId><version>1.0</version></project>")
                .getBytes(StandardCharsets.UTF_8));
        Files.write(version.resolve("server-lib-1.0.jar"), new byte[0]);
        final Project project = ProjectBuilder.builder().withProjectDir(folder.resolve("project").toFile()).build();
        project.getRepositories().maven(repository -> repository.setUrl(folder.resolve("repo").toUri()));
        return project;
    }

    @Test
    void fetchesWhatAServerRunsOnFromTheProjectsRepositoriesAndSaysWhatItCantFetch() throws IOException {
        final GradleLibraries libraries = new GradleLibraries(projectWithRepository());
        final List<File> fetched = libraries.fetch(Collections.singletonList(LIBRARY), "io.zonky.test.postgres");
        assertAll(
                () -> assertThat(fetched).extracting(File::getName).containsExactly("server-lib-1.0.jar"),
                () -> assertThat(catchThrowable(() -> libraries.fetch(
                        Collections.singletonList("org.example:missing:1.0"), "none")))
                        .isInstanceOf(IOException.class).hasMessageContaining("org.example:missing:1.0"));
    }
}
