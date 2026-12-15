package io.github.fiftieshousewife.airgap.localstart.web;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;

/** The body a request sends, and the first mebibyte of the one its response holds, as UTF-8 text. */
public final class HttpBodies {

    private static final int MOST_BYTES = 1 << 20;

    private HttpBodies() {
    }

    /**
     * @param connection a connection not yet sent
     * @param contentType the body's content type; empty for a request with no body, which sends nothing
     * @param body the text sent, as UTF-8
     * @throws IOException if it can't be sent
     */
    public static void write(final HttpURLConnection connection, final String contentType, final String body)
            throws IOException {
        if (!contentType.isEmpty()) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", contentType);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }
        }
    }

    /**
     * @param connection a connection whose response has come
     * @param status the response's status, which says whether its body is an error's
     * @return the response's body
     * @throws IOException if it can't be read
     */
    public static String read(final HttpURLConnection connection, final int status) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream in = status >= 400 ? connection.getErrorStream() : connection.getInputStream()) {
            final byte[] buffer = new byte[8192];
            for (int read = in == null ? -1 : in.read(buffer); read >= 0 && bytes.size() < MOST_BYTES;
                    read = in.read(buffer)) {
                bytes.write(buffer, 0, read);
            }
        }
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    }
}
