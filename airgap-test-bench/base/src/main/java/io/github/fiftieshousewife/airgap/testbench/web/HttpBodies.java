package io.github.fiftieshousewife.airgap.testbench.web;

import io.github.fiftieshousewife.airgap.testbench.files.StreamBytes;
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
        try (InputStream in = status >= 400 ? connection.getErrorStream() : connection.getInputStream()) {
            return in == null ? "" : new String(StreamBytes.upTo(in, MOST_BYTES), StandardCharsets.UTF_8);
        }
    }
}
