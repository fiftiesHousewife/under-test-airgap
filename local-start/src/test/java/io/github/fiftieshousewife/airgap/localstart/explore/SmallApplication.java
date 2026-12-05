package io.github.fiftieshousewife.airgap.localstart.explore;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.ByteArrayOutputStream;
import java.io.File;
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
import java.util.Map;

// A small application behind a login, for the explorer's tests: each statement it "sends" is a line in the record, as
// the agent writes it, one for each path, another for the item its list names, and another for a group its form
// creates, only when sent with its create button pressed; one page always fails, with a 500.
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
final class SmallApplication {

    private static final String LOGIN = "<form action=\"login.action\" method=\"post\"><input name=\"username\">"
            + "<input type=\"password\" name=\"password\"><input type=\"submit\" value=\"Go\"></form>";
    private static final String INDEX = "<a href=\"list.action\">list</a><a href=\"logout.action\">out</a>"
            + "<script>$.ajax({url: '${pageContext.request.contextPath}/item.action?id='});</script>"
            + "<form action=\"group.action\" method=\"post\"><input name=\"name\"><input type=\"submit\""
            + " name=\"create\" value=\"Create\"><input type=\"submit\" name=\"cancel\" value=\"Cancel\"></form>"
            + "<a href=\"broken.action\">broken</a>";

    private SmallApplication() {
    }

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
            sent(record, statement(path, exchange.getRequestURI().getQuery() + "&" + form));
        }
        final byte[] body = page(path, in).getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders("/broken.action".equals(path) ? 500 : 200, body.length);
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

    // The statement a request sends: one for each path, another for the item the list named, and another for a group
    // created
    private static String statement(final String path, final String sent) {
        final boolean found = "/item.action".equals(path) && sent.startsWith("id=order-7&");
        final boolean created = "/group.action".equals(path) && sent.contains("create=Create");
        return path.substring(1) + (found ? "-found" : "") + (created ? "-created" : "");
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

    // Explores the application, logging in with the values the settings give, or replays the behaviours approved
    static void explore(final Path folder, final Path record, final File approved)
            throws IOException, InterruptedException {
        final HttpServer server = application(record);
        final String settings = "{\"base\": \"http://127.0.0.1:" + server.getAddress().getPort() + "\", \"start\":"
                + " [\"/login.jsp\"], \"values\": {\"username\": \"admin\", \"password\": \"secret\"},"
                + " \"patience\": 30}";
        try {
            Explorer.builder().settings(ExploreSettings.of((Map<?, ?>) JsonText.parse(settings)))
                    .record(record.toFile()).log(folder.resolve("explore.jsonl").toFile()).approved(approved)
                    .build().run();
        } finally {
            server.stop(0);
        }
    }
}
