package io.github.fiftieshousewife.airgap.localstart.servers;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

// A system stood in for by recorded responses, for the tests that start its server: its settings, its responses, how
// to record them, and a request to the server
@SuppressFBWarnings(value = "URLCONNECTION_SSRF_FD", justification = "The tests' own stand-in server, on loopback")
public final class RecordedSystems {

    public static final String SETTINGS = "{\"systems\": [{\"id\": \"rates\", \"addresses\": "
            + "[\"https://rates.example.invalid/api\"], \"approach\": \"recorded-responses\", "
            + "\"settings\": [\"rates.url\"]}]}";
    public static final String RESPONSES = "{\"responses\": [{\"path\": \"/api/rates\", \"body\": {\"GBP\": 1.25}},"
            + " {\"method\": \"POST\", \"path\": \"/api/quotes\", \"status\": 201, \"body\": \"made\"}]}";

    private RecordedSystems() {
    }

    public static void record(final Path root, final String system, final String responses) throws IOException {
        final Path folder = Files.createDirectories(root.resolve(RecordedResponses.FOLDER));
        Files.write(folder.resolve(system + ".json"), responses.getBytes(StandardCharsets.UTF_8));
    }

    public static String answer(final String url, final String method) throws IOException {
        final HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
        connection.setRequestMethod(method);
        try (InputStream body = connection.getInputStream()) {
            final ByteArrayOutputStream read = new ByteArrayOutputStream();
            for (int b = body.read(); b >= 0; b = body.read()) {
                read.write(b);
            }
            return connection.getResponseCode() + " " + connection.getContentType() + " "
                    + new String(read.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
