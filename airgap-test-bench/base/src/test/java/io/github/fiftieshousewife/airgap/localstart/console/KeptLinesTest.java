package io.github.fiftieshousewife.airgap.localstart.console;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each line is shown and kept in console.txt, which a new run writes afresh
class KeptLinesTest {

    @Test
    void showsEachLineAndKeepsItInTheFileANewRunWritesAfresh(@TempDir final Path folder) throws IOException {
        final File file = new File(folder.toFile(), KeptLines.NAME);
        new KeptLines(folder.toFile(), ignoredLine -> { }).accept("an earlier run");
        final List<String> shown = new ArrayList<>();
        final KeptLines lines = new KeptLines(folder.toFile(), shown::add);
        lines.accept("-- launch 1");
        lines.accept("  [ok] ready");
        assertAll(
                () -> assertThat(shown).containsExactly("-- launch 1", "  [ok] ready"),
                () -> assertThat(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8))
                        .isEqualTo("-- launch 1\n  [ok] ready\n"));
    }
}
