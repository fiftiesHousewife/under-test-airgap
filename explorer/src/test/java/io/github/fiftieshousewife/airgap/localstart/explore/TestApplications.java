package io.github.fiftieshousewife.airgap.localstart.explore;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.localstart.servers.Login;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Small applications for the explorer's tests, served on this machine by the JDK's own HTTP server: each statement one
 * "sends" is a line in the record, as the agent writes it.
 */
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
public final class TestApplications {

    private TestApplications() {
    }

    /** An application under test: how it answers, recording what it sends, and the explore settings for it. */
    @SuppressForbidden("The JDK's own HTTP server's exchange, which the application answers")
    public interface Application {
        /**
         * @param exchange a request and its answer
         * @param record the agent's record of the SQL sent, which the application writes
         * @throws IOException if the answer can't be sent
         */
        void answer(HttpExchange exchange, Path record) throws IOException;

        /**
         * @param port the port the application listens on
         * @return the explore settings, as JSON
         */
        String settings(int port);

        /**
         * @return the command that starts it, whose class path the explorer reads the code at a failure's frame from;
         *     none if it has none
         * @throws IOException if its class path can't be found
         */
        default List<String> start() throws IOException {
            return Collections.emptyList();
        }

        /** @return whether the explorer runs only the API document's creates */
        default boolean createsOnly() {
            return false;
        }
    }

    /**
     * @param folder where the explorer writes its log and behaviours, and the application its record, calls-sql.jsonl
     * @param approved the behaviours to replay, or null to explore
     * @throws IOException if the application can't be served or the explorer's files written
     * @throws InterruptedException if the explorer is stopped
     */
    public static void explore(final Path folder, final File approved, final Application application)
            throws IOException, InterruptedException {
        final Path record = folder.resolve("calls-sql.jsonl");
        final HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> application.answer(exchange, record));
        server.start();
        try {
            Explorer.builder().settings(ExploreSettings.of((Map<?, ?>) JsonText.parse(application.settings(
                    server.getAddress().getPort())))).record(record.toFile())
                    .routes(folder.resolve("calls-routes.jsonl").toFile())
                    .log(folder.resolve("explore.jsonl").toFile()).approved(approved).start(application.start())
                    .createsOnly(application.createsOnly())
                    .login(new Login(Collections.emptyMap(), Login.SUBJECT)).build().run();
        } finally {
            server.stop(0);
        }
    }

    /**
     * @param in what a request sent
     * @return all of it
     * @throws IOException if it can't be read
     */
    public static byte[] readAll(final InputStream in) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final byte[] buffer = new byte[1024];
        for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
            bytes.write(buffer, 0, read);
        }
        return bytes.toByteArray();
    }

    /**
     * @param record the agent's record of the SQL sent
     * @param id the statement the application "sent"
     * @throws IOException if it can't be written
     */
    public static void sent(final Path record, final String id) throws IOException {
        Files.write(record, Collections.singletonList("{\"line\":\"statement\",\"id\":\"" + id + "\"}"),
                StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    /**
     * @param folder where the explorer ran
     * @return each request its log holds, in the order sent
     * @throws IOException if the log can't be read
     */
    public static List<Map<?, ?>> tries(final Path folder) throws IOException {
        return Files.readAllLines(folder.resolve("explore.jsonl"), StandardCharsets.UTF_8).stream()
                .map(line -> (Map<?, ?>) JsonText.parse(line)).filter(line -> line.containsKey("status"))
                .collect(Collectors.toList());
    }

    /**
     * @param exchange the request to respond to
     * @param status the response's status
     * @param text its body, none if empty
     * @throws IOException if the response can't be written
     */
    public static void respond(final HttpExchange exchange, final int status, final String text) throws IOException {
        final byte[] body = text.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    /**
     * @param near a class beside the resource
     * @param name the resource's name relative to it
     * @return its text
     * @throws IOException if it can't be read
     */
    public static String resource(final Class<?> near, final String name) throws IOException {
        try (InputStream in = near.getResourceAsStream(name)) {
            return new String(readAll(in), StandardCharsets.UTF_8);
        }
    }
}
