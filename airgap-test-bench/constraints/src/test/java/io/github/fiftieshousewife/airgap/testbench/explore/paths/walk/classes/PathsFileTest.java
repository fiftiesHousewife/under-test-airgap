package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PathsFileTest {

    @Test
    @DisplayName("A paths file is read when its stamp is the one expected, and refused when it isn't")
    void readsOnlyAFileStampedForTheSameClasses(@TempDir final Path folder) throws IOException {
        final Path file = folder.resolve("handler.paths");
        try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(file))) {
            out.writeUTF("stamp-1");
            out.writeObject(new ArrayList<>(Arrays.asList("a path", "another")));
        }
        final ClassLoader loader = PathsFileTest.class.getClassLoader();
        assertAll(
                () -> assertThat(PathsFile.read(file, "stamp-1", loader)).isEqualTo(Arrays.asList("a path", "another")),
                () -> assertThatThrownBy(() -> PathsFile.read(file, "stamp-2", loader))
                        .isInstanceOf(IOException.class)
                        .hasMessageContaining("write it again"));
    }
}
