package io.github.fiftieshousewife.airgap.localstart.explore.record;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;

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
}
