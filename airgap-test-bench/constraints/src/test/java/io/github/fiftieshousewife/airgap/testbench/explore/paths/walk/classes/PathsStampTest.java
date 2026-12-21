package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Handler;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PathsStampTest {

    @Test
    @DisplayName("The stamp is the same for the same classes, and changes when a class file changes")
    void changesWithTheClasses(@TempDir final Path folder) throws IOException {
        final Path file = folder.resolve("Handler.class");
        try (InputStream in = Handler.class.getResourceAsStream("Handler.class")) {
            Files.copy(in, file);
        }
        final String first = PathsStamp.ofFolderList(folder.toString());
        final String again = PathsStamp.ofFolderList(folder.toString());
        Files.write(file, new byte[] {0}, StandardOpenOption.APPEND);
        final String changed = PathsStamp.ofFolderList(folder.toString());
        assertAll(
                () -> assertThat(again).isEqualTo(first),
                () -> assertThat(changed).isNotEqualTo(first));
    }
}
