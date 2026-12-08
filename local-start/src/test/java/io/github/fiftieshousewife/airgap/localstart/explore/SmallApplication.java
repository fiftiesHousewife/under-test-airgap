package io.github.fiftieshousewife.airgap.localstart.explore;

import com.sun.net.httpserver.HttpExchange;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

// A small application behind a login, for the explorer's tests: each statement it "sends" is a line in the record, as
// the agent writes it, one for each path, another for the item its list names, and another for a group its form
// creates, only when sent with its create button pressed; one page always fails, with a 500.
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
final class SmallApplication implements TestApplications.Application {

    private static final String LOGIN = "<form action=\"login.action\" method=\"post\"><input name=\"username\">"
            + "<input type=\"password\" name=\"password\"><input type=\"submit\" value=\"Go\"></form>";
    private static final String INDEX = "<a href=\"list.action\">list</a><a href=\"logout.action\">out</a>"
            + "<script>$.ajax({url: '${pageContext.request.contextPath}/item.action?id='});</script>"
            + "<form action=\"group.action\" method=\"post\"><input name=\"name\"><input type=\"submit\""
            + " name=\"create\" value=\"Create\"><input type=\"submit\" name=\"cancel\" value=\"Cancel\"></form>"
            + "<a href=\"broken.action\">broken</a>";

    private static void reply(final HttpExchange exchange, final Path record) throws IOException {
        final String path = exchange.getRequestURI().getPath();
        final String form = new String(TestApplications.readAll(exchange.getRequestBody()), StandardCharsets.UTF_8);
        final boolean in = String.valueOf(exchange.getRequestHeaders().getFirst("Cookie")).contains("session=in");
        if (isLogin(path, form)) {
            loggedIn(exchange, record);
            return;
        }
        if (in && !"/login.jsp".equals(path)) {
            TestApplications.sent(record, statement(path, exchange.getRequestURI().getQuery() + "&" + form));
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
        TestApplications.sent(record, "login");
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

    // Explores the application, logging in with the values the settings give, or replays the behaviours approved
    static void explore(final Path folder, final File approved) throws IOException, InterruptedException {
        TestApplications.explore(folder, approved, new SmallApplication());
    }

    @Override
    public void answer(final HttpExchange exchange, final Path record) throws IOException {
        reply(exchange, record);
    }

    @Override
    public String settings(final int port) {
        return "{\"base\": \"http://127.0.0.1:" + port + "\", \"start\": [\"/login.jsp\"], \"values\":"
                        + " {\"username\": \"admin\", \"password\": \"secret\"}, \"patience_per_route\": 3}";
    }
}
