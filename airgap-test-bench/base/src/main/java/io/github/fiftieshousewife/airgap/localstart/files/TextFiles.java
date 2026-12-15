package io.github.fiftieshousewife.airgap.localstart.files;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/**
 * A whole text file, read or written in UTF-8: a read can give a default when there is no file, and a write makes the
 * folder the file goes in first.
 */
public final class TextFiles {

    private TextFiles() {
    }

    /**
     * @param file a text file
     * @return its text
     * @throws IOException if it can't be read
     */
    public static String read(final File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    /**
     * @param file a text file, which may not be there
     * @param otherwise the text if it isn't
     * @return its text, or the default
     * @throws IOException if it is there but can't be read
     */
    public static String readOr(final File file, final String otherwise) throws IOException {
        return file.isFile() ? read(file) : otherwise;
    }

    /**
     * @param file where to write, its folder made if need be
     * @param text the whole text
     * @throws IOException if it can't be written
     */
    public static void write(final File file, final String text) throws IOException {
        Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * @param file where to write, its folder made if need be
     * @param lines each line, each ended by the line separator
     * @throws IOException if it can't be written
     */
    public static void write(final File file, final List<String> lines) throws IOException {
        Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
        Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
    }
}
