package io.github.fiftieshousewife.airgap.localstart.explore.entities;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

// The bytes of one entry of a jar
final class ClassBytes {

    private static final int BUFFER = 8192;

    private ClassBytes() {
    }

    static byte[] read(final ZipFile zip, final ZipEntry entry) throws IOException {
        try (InputStream in = zip.getInputStream(entry); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            final byte[] buffer = new byte[BUFFER];
            for (int got = in.read(buffer); got > 0; got = in.read(buffer)) {
                out.write(buffer, 0, got);
            }
            return out.toByteArray();
        }
    }
}
