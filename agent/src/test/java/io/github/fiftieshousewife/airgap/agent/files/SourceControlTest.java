package io.github.fiftieshousewife.airgap.agent.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Whether a file inside the project would be there on a fresh checkout: tracked by git, made by the build, or git's
// own; found from the build's root, which may be a module below the working tree's top.
class SourceControlTest {

    private static Path workingTree(final Path top) throws IOException {
        Files.createDirectories(top.resolve(".git"));
        Files.write(top.resolve(".git").resolve("index"), IndexBytes.padded(2, "README.md", "orders/src/App.java"));
        return top;
    }

    @Test
    void hasTrackedFilesAndTheBuildsOutputButNotOthers(@TempDir final Path folder) throws IOException {
        final Path top = workingTree(folder);
        final SourceControl source = SourceControl.around(top.resolve("orders").toString());

        assertAll(
                () -> assertThat(source.has(top.resolve("README.md").toString())).isTrue(),
                () -> assertThat(source.has(top.resolve("orders/src/App.java").toString())).isTrue(),
                () -> assertThat(source.has(top.resolve("orders/build/resources/test/keys.jks").toString())).isTrue(),
                () -> assertThat(source.has(top.resolve("target/classes/app.properties").toString())).isTrue(),
                () -> assertThat(source.has(top.resolve(".git/config").toString())).isTrue(),
                () -> assertThat(source.has(top.resolve(".env").toString())).as("untracked").isFalse(),
                () -> assertThat(source.has(top.resolve("orders/application-local.yml").toString())).isFalse(),
                () -> assertThat(source.has(folder.getParent().resolve("elsewhere.txt").toString())).isFalse(),
                () -> assertThat(source.contains(top.resolve(".env").toString())).isTrue(),
                () -> assertThat(source.contains(folder.getParent().resolve("x").toString())).isFalse());
    }

    @Test
    void findsAWorktreesIndexThroughItsGitFile(@TempDir final Path folder) throws IOException {
        final Path gitFolder = Files.createDirectories(folder.resolve("main-checkout/.git/worktrees/feature"));
        Files.write(gitFolder.resolve("index"), IndexBytes.padded(2, "README.md"));
        final Path top = Files.createDirectories(folder.resolve("feature"));
        Files.write(top.resolve(".git"), ("gitdir: " + gitFolder + "\n").getBytes(StandardCharsets.UTF_8));
        final SourceControl source = SourceControl.around(top.toString());

        assertAll(
                () -> assertThat(source.has(top.resolve("README.md").toString())).isTrue(),
                () -> assertThat(source.has(top.resolve(".env").toString())).isFalse());
    }

    @Test
    void hasEveryFileInsideTheRootWhenItCantTellWhichAreTracked(@TempDir final Path folder) throws IOException {
        final Path noGit = Files.createDirectories(folder.resolve("no-git"));
        final Path brokenGitFile = Files.createDirectories(folder.resolve("broken"));
        Files.write(brokenGitFile.resolve(".git"), "not a git file".getBytes(StandardCharsets.UTF_8));
        final Path unreadableIndex = Files.createDirectories(folder.resolve("unreadable"));
        Files.createDirectories(unreadableIndex.resolve(".git"));
        Files.write(unreadableIndex.resolve(".git/index"), "not an index".getBytes(StandardCharsets.UTF_8));

        assertAll(
                () -> assertThat(SourceControl.around(noGit.toString()).has(noGit.resolve(".env").toString()))
                        .isTrue(),
                () -> assertThat(SourceControl.around(brokenGitFile.toString())
                        .has(brokenGitFile.resolve(".env").toString())).isTrue(),
                () -> assertThat(SourceControl.around(unreadableIndex.toString())
                        .has(unreadableIndex.resolve(".env").toString())).isTrue(),
                () -> assertThat(SourceControl.around(noGit.toString()).has(folder.resolve("x").toString()))
                        .as("outside the root").isFalse());
    }
}
