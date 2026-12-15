package io.github.fiftieshousewife.airgap.localstart.files;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Text files for tests, as UTF-8, their folders made as needed. */
public final class TestFiles {

    private TestFiles() {
    }

    /**
     * @param file the file to write
     * @param text what to write in it
     * @throws IOException if it can't be written
     */
    public static void write(final Path file, final String text) throws IOException {
        Files.createDirectories(file.toAbsolutePath().resolveSibling("."));
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * @param file the file to read
     * @return its text
     * @throws IOException if it can't be read
     */
    public static String read(final Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
