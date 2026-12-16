package io.github.fiftieshousewife.airgap.testbench.files;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * The bytes of an input stream, read to its end, as Java 9's {@code InputStream.readAllBytes} reads them, for the
 * modules that run on Java 8. Neither method closes the stream.
 */
public final class StreamBytes {

    private static final int CHUNK = 8192;

    private StreamBytes() {
    }

    /**
     * @param in the stream to read to its end
     * @return every byte it holds
     * @throws IOException if it can't be read
     */
    public static byte[] all(final InputStream in) throws IOException {
        return upTo(in, Long.MAX_VALUE);
    }

    /**
     * Reads until the stream ends or more than {@code most} bytes have been read, so a caller can tell a stream that
     * is too long by the length of what comes back.
     *
     * @param in the stream to read
     * @param most the most bytes wanted
     * @return the bytes read: at most {@code most} if the stream held no more, else more than {@code most}
     * @throws IOException if it can't be read
     */
    public static byte[] upTo(final InputStream in, final long most) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final byte[] chunk = new byte[CHUNK];
        for (int read = in.read(chunk); read >= 0 && bytes.size() <= most; read = in.read(chunk)) {
            bytes.write(chunk, 0, read);
        }
        return bytes.toByteArray();
    }
}
