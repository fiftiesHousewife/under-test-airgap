package io.github.fiftieshousewife.airgap.localstart.explore.record;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.function.Consumer;

/**
 * A file of lines the application under the agent is still writing, read as it grows: each time, the whole lines
 * written since the last read, up to the last whole line, since the next may be half written; all of them again if
 * the file was started afresh.
 */
public final class GrowingFile {

    private final File file;
    private long read;

    /** @param file the file, which may not exist yet */
    public GrowingFile(final File file) {
        this.file = file;
    }

    /**
     * Moves past every whole line written so far, so the next read holds only those written after.
     *
     * @throws IOException if the file can't be read
     */
    public void skipToEnd() throws IOException {
        if (!file.isFile()) {
            return;
        }
        try (RandomAccessFile lines = new RandomAccessFile(file, "r")) {
            long end = lines.length();
            while (end > 0 && !endsALine(lines, end)) {
                end--;
            }
            read = end;
        }
    }

    /**
     * Hands over each whole line written since the last read, one at a time, as {@link #gained()} returns them
     * together, so a long file is never held at once.
     *
     * @param each what takes each line
     * @throws IOException if the file can't be read
     */
    public void eachGained(final Consumer<String> each) throws IOException {
        final long from = read;
        skipToEnd();
        final long start = read < from ? 0 : from;
        if (read == start) {
            return;
        }
        try (InputStream bytes = Files.newInputStream(file.toPath())) {
            skipTo(bytes, start);
            final BufferedReader lines = new BufferedReader(new InputStreamReader(bytes, StandardCharsets.UTF_8));
            long at = start;
            String line = lines.readLine();
            while (line != null && at < read) {
                each.accept(line);
                at += line.getBytes(StandardCharsets.UTF_8).length + 1;
                line = lines.readLine();
            }
        }
    }

    /**
     * @return the whole lines written since the last read; all of them if the file was started afresh
     * @throws IOException if the file can't be read
     */
    public String gained() throws IOException {
        if (!file.isFile()) {
            return "";
        }
        try (RandomAccessFile lines = new RandomAccessFile(file, "r")) {
            read = lines.length() < read ? 0 : read;
            final byte[] bytes = new byte[(int) (lines.length() - read)];
            lines.seek(read);
            lines.readFully(bytes);
            int whole = bytes.length;
            while (whole > 0 && bytes[whole - 1] != '\n') {
                whole--;
            }
            read += whole;
            return new String(bytes, 0, whole, StandardCharsets.UTF_8);
        }
    }

    private static void skipTo(final InputStream bytes, final long start) throws IOException {
        long skipped = 0;
        while (skipped < start) {
            final long now = bytes.skip(start - skipped);
            if (now <= 0) {
                throw new EOFException("The file ended before byte " + start);
            }
            skipped += now;
        }
    }

    private static boolean endsALine(final RandomAccessFile lines, final long end) throws IOException {
        lines.seek(end - 1);
        return lines.read() == '\n';
    }
}
