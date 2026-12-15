package io.github.fiftieshousewife.airgap.agent.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

// The paths a git index lists, read from its bytes in each version of the format.
class GitIndexTest {

    @Test
    void readsVersionsTwoAndThree() {
        assertAll(
                () -> assertThat(GitIndex.paths(IndexBytes.padded(2, "README.md", "src/main/App.java")))
                        .containsExactlyInAnyOrder("README.md", "src/main/App.java"),
                () -> assertThat(GitIndex.paths(IndexBytes.padded(3, "a1234567", "docs/é.md")))
                        .containsExactlyInAnyOrder("a1234567", "docs/é.md"));
    }

    @Test
    void readsVersionFoursPathsFromTheOneBefore() {
        final String longName = String.join("", Collections.nCopies(130, "a")) + ".txt";
        final byte[] index = IndexBytes.prefixed(new int[] {0}, "src/main/App.java", new int[] {8}, "Main.java",
                new int[] {18}, longName, new int[] {0x80, 0x02}, "b");

        assertThat(GitIndex.paths(index)).as("130 to drop takes two bytes")
                .containsExactlyInAnyOrder("src/main/App.java", "src/main/Main.java", longName, "aaaab");
    }

    @Test
    void refusesWhatIsntAnIndexItCanRead() {
        final byte[] cutShort = Arrays.copyOf(IndexBytes.padded(2, "README.md"), 30);
        final byte[] version5 = IndexBytes.padded(2, "README.md");
        version5[7] = 5;
        final byte[] version1 = IndexBytes.padded(2, "README.md");
        version1[7] = 1;

        assertAll(
                () -> assertThat(GitIndex.paths("not an index".getBytes(StandardCharsets.UTF_8))).isNull(),
                () -> assertThat(GitIndex.paths(new byte[4])).isNull(),
                () -> assertThat(GitIndex.paths(cutShort)).isNull(),
                () -> assertThat(GitIndex.paths(version5)).isNull(),
                () -> assertThat(GitIndex.paths(version1)).isNull());
    }

    // This repo's own index, as git wrote it, where the tests run from a checkout.
    @Test
    void readsARealIndex() throws IOException {
        final Path index = Paths.get("..", ".git", "index");
        assumeTrue(Files.isRegularFile(index), "not run from a git checkout");

        assertThat(GitIndex.paths(Files.readAllBytes(index))).contains("airgap-agent/build.gradle.kts", "README.md");
    }
}
