package io.github.fiftieshousewife.airgap.localstart.console;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.function.Consumer;

/**
 * The console's lines, shown and kept in a file as each is shown, so a run's console can be read again without
 * piping the build's output, which would cost the build tool its live console. The file, {@code NAME}, is written
 * afresh each run, beside the loop's other files.
 */
public final class KeptLines implements Consumer<String> {

    public static final String NAME = "console.txt";

    private final File file;
    private final Consumer<String> shown;

    /**
     * @param folder the loop's folder, such as build/airgap/local-start
     * @param shown where each line is shown, such as the build's log
     * @throws IOException if the file can't be made
     */
    public KeptLines(final File folder, final Consumer<String> shown) throws IOException {
        this.file = new File(folder, NAME);
        this.shown = shown;
        Files.createDirectories(folder.toPath());
        Files.write(file.toPath(), new byte[0]);
    }

    @Override
    public void accept(final String line) {
        shown.accept(line);
        try {
            Files.write(file.toPath(), (line + "\n").getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
        } catch (IOException failed) {
            throw new UncheckedIOException(failed);
        }
    }
}
