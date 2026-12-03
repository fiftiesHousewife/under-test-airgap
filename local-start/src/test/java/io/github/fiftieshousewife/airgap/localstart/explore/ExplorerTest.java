package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.fiftieshousewife.airgap.localstart.json.JsonText;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The explorer logs in with the values the settings give, reads the links and the addresses in scripts of the pages
// behind the login, gives a field a value an earlier answer held (an id a list returned), and so makes the application
// send each statement it can; it never follows a link to avoid, and logs field names, never values.
class ExplorerTest {

    private static final String LOGIN = "<form action=\"login.action\" method=\"post\"><input name=\"username\">"
            + "<input type=\"password\" name=\"password\"><input type=\"submit\" value=\"Go\"></form>";
    private static final String INDEX = "<a href=\"list.action\">list</a><a href=\"logout.action\">out</a>"
            + "<script>$.ajax({url: '${pageContext.request.contextPath}/item.action?id='});</script>";

    // A small application: each statement it "sends" is a line in the record, as the agent writes it
    private static HttpServer application(final Path record) throws IOException {
        final HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> answer(exchange, record));
        server.start();
        return server;
    }

    private static void answer(final HttpExchange exchange, final Path record) throws IOException {
        final String path = exchange.getRequestURI().getPath();
        final String form = new String(readAll(exchange), StandardCharsets.UTF_8);
        final boolean in = String.valueOf(exchange.getRequestHeaders().getFirst("Cookie")).contains("session=in");
        if (isLogin(path, form)) {
            loggedIn(exchange, record);
            return;
        }
        if (in && !"/login.jsp".equals(path)) {
            sent(record, statement(path, String.valueOf(exchange.getRequestURI().getQuery())));
        }
        final byte[] body = page(path, in).getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    private static boolean isLogin(final String path, final String form) {
        return "/login.action".equals(path) && form.contains("username=admin") && form.contains("password=secret");
    }

    private static void loggedIn(final HttpExchange exchange, final Path record) throws IOException {
        exchange.getResponseHeaders().add("Set-Cookie", "session=in; Path=/");
        exchange.getResponseHeaders().add("Location", "/index.jsp");
        sent(record, "login");
        exchange.sendResponseHeaders(302, -1);
        exchange.close();
    }

    // The statement a request sends: one for each path, and another for the item the list named
    private static String statement(final String path, final String query) {
        return path.substring(1) + ("/item.action".equals(path) && "id=order-7".equals(query) ? "-found" : "");
    }

    private static String page(final String path, final boolean in) {
        final Map<String, String> pages = new HashMap<>();
        pages.put("/login.jsp", LOGIN);
        pages.put("/index.jsp", in ? INDEX : LOGIN);
        pages.put("/list.action", in ? "{\"rows\":[{\"id\":\"order-7\"}]}" : LOGIN);
        return pages.getOrDefault(path, "");
    }

    private static byte[] readAll(final HttpExchange exchange) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final byte[] buffer = new byte[1024];
        for (int read = exchange.getRequestBody().read(buffer); read >= 0;
                read = exchange.getRequestBody().read(buffer)) {
            bytes.write(buffer, 0, read);
        }
        return bytes.toByteArray();
    }

    private static void sent(final Path record, final String id) throws IOException {
        Files.write(record, Collections.singletonList("{\"line\":\"statement\",\"id\":\"" + id + "\"}"),
                StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private static void explore(final Path folder, final Path record) throws IOException, InterruptedException {
        final HttpServer server = application(record);
        final String settings = "{\"base\": \"http://127.0.0.1:" + server.getAddress().getPort() + "\", \"start\":"
                + " [\"/login.jsp\"], \"values\": {\"username\": \"admin\", \"password\": \"secret\"},"
                + " \"patience\": 30}";
        try {
            Explorer.builder().settings(ExploreSettings.of((Map<?, ?>) JsonText.parse(settings)))
                    .record(record.toFile()).log(folder.resolve("explore.jsonl").toFile()).build().run();
        } finally {
            server.stop(0);
        }
    }

    @Test
    void logsInFollowsWhatPagesNameAndUsesWhatTheyAnswered(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final Path record = folder.resolve("calls-sql.jsonl");
        explore(folder, record);
        final String statements = new String(Files.readAllBytes(record), StandardCharsets.UTF_8);
        final List<String> log = Files.readAllLines(folder.resolve("explore.jsonl"), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(statements).contains("\"login\"", "\"index.jsp\"", "\"list.action\"",
                        "\"item.action-found\"").doesNotContain("logout"),
                () -> assertThat(String.join("\n", log)).contains("\"fields\":[\"username\",\"password\"]")
                        .doesNotContain("secret"),
                () -> assertThat(log.get(log.size() - 1)).startsWith("{\"summary\":{\"routes\":")
                        .contains("\"statements\":6"));
    }
}
