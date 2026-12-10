package io.github.fiftieshousewife.airgap.localstart.web;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.Getter;

/**
 * A route the agent kept as the application's framework registered it, in {@code <report>-routes.jsonl}, as a request
 * the explorer can send: each path variable given 1, but a variable of Spring Boot Actuator's or springdoc's, which
 * takes a name the explorer finds (see FrameworkNames), a route for any method sent as a GET (see
 * {@link #isAnyMethod}), each field given no value, and a parameter that chooses it ({@code action=cancel}) given its
 * value; its handler, as the agent names it ({@code org.example.OwnerController.showOwner}), or empty; and whether
 * the handler reads a JSON body, with that body's properties. A path with a wildcard can't be sent, so is left out.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The report's folder, which the loop made")
@Getter
public final class RegisteredRoute {

    private static final Pattern VARIABLE = Pattern.compile("\\{[^}]*}");
    private static final Pattern NAMED = Pattern.compile("\\.actuate\\.|^org\\.springdoc\\.");
    private static final String ANY = "*";

    private final String method;
    private final URL url;
    private final boolean anyMethod;
    private final Map<String, String> fields = new LinkedHashMap<>();
    private final List<String> bodyFields = new ArrayList<>();
    private String handler = "";
    private boolean jsonBody;

    private RegisteredRoute(final String method, final URL url) {
        this.anyMethod = ANY.equals(method);
        this.method = anyMethod ? "GET" : method;
        this.url = url;
    }

    /**
     * @param report a start's report
     * @return the file of routes beside it
     */
    public static File fileFor(final File report) {
        final String name = report.getName();
        final String bare = name.endsWith(".jsonl") ? name.substring(0, name.length() - ".jsonl".length()) : name;
        return new File(report.getAbsoluteFile().getParentFile(), bare + "-routes.jsonl");
    }

    /**
     * @param file the file of routes, or null
     * @param root the application's root address
     * @return each route the file lists; none if there is no file. A line cut off as a start was stopped is left out
     * @throws IOException if the file can't be read
     */
    public static List<RegisteredRoute> read(final File file, final URL root) throws IOException {
        if (file == null || !file.isFile()) {
            return Collections.emptyList();
        }
        final List<RegisteredRoute> routes = new ArrayList<>();
        for (final String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
            routeIn(line, root).ifPresent(routes::add);
        }
        return routes;
    }

    // The route a line holds, if it can be sent: a line cut off as a start was stopped is written again next start,
    // and a path no URL can hold is left out
    private static Optional<RegisteredRoute> routeIn(final String line, final URL root) {
        try {
            final Map<?, ?> fields = Values.object(JsonText.parse(line), "a route");
            final String path = Values.text(fields, "path", "");
            return sendable(path) ? Optional.of(routeOf(fields, path, root)) : Optional.empty();
        } catch (IllegalArgumentException | MalformedURLException unreadable) {
            return Optional.empty();
        }
    }

    private static boolean sendable(final String path) {
        return path.startsWith("/") && !path.contains(ANY);
    }

    private static RegisteredRoute routeOf(final Map<?, ?> line, final String path, final URL root)
            throws MalformedURLException {
        final String method = Values.text(line, "method", "GET");
        final String handler = Values.text(line, "handler", "");
        final RegisteredRoute route = new RegisteredRoute(method, Urls.under(root, NAMED.matcher(handler).find()
                ? path.replace("{", "%7B").replace("}", "%7D") : VARIABLE.matcher(path).replaceAll("1")));
        route.handler = handler;
        route.jsonBody = Boolean.TRUE.equals(line.get("json_body"));
        list(line.get("body_fields")).forEach(field -> route.bodyFields.add(String.valueOf(field)));
        for (final Object field : list(line.get("fields"))) {
            route.fields.put(String.valueOf(field), "");
        }
        for (final Object selector : list(line.get("selectors"))) {
            addSelector(route, String.valueOf(selector));
        }
        return route;
    }

    // A parameter that chooses the handler: name=value is sent with that value, a bare name with none; a negated one,
    // !name or name!=value, is left out
    private static void addSelector(final RegisteredRoute route, final String selector) {
        if (selector.contains("!")) {
            return;
        }
        final int equals = selector.indexOf('=');
        route.fields.put(equals < 0 ? selector : selector.substring(0, equals),
                equals < 0 ? "" : selector.substring(equals + 1));
    }

    private static List<?> list(final Object value) {
        return value instanceof List ? (List<?>) value : Collections.emptyList();
    }
}
