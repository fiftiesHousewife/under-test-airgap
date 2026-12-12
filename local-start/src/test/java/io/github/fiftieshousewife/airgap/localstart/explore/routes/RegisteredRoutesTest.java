package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import io.github.fiftieshousewife.airgap.localstart.web.RegisteredRoute;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The routes the agent kept as the application registered them join the route table: each with its fields and the
// parameters that choose it; one for any method as a GET only where no page names its path, giving way to a page's
// route found later; one whose handler reads a JSON body sent a JSON object; and none ahead of a page's form the
// settings give values for, or the login the settings hold where no page holds its form. Each is sent with its own
// method, and with a body only if its method sends one: Java's HTTP client sends a GET with a body as a POST.
class RegisteredRoutesTest {

    private static final String ACTUATOR_HANDLER = "org.springframework.boot.webmvc.actuate.endpoint.web"
            + ".AbstractWebMvcEndpointHandlerMapping$OperationHandler.handle";

    private static final Resource LOGIN = new Resource("login.html",
            "<form action=\"/login.do\" method=\"post\"><input name=\"user\"></form>");

    private static ExploreSettings settings(final String more) {
        return ExploreSettings.of((Map<?, ?>) JsonText.parse("{\"base\": \"http://localhost:8080\", \"start\": [\"/\"]"
                + more + "}"));
    }

    private static File registered(final Path folder, final String... lines) throws IOException {
        return Files.write(folder.resolve("calls-routes.jsonl"), Arrays.asList(lines), StandardCharsets.UTF_8).toFile();
    }

    @Test
    void addsEachRouteTheApplicationRegistered(@TempDir final Path folder) throws IOException {
        final RouteTable table = RouteTable.seeded(settings(""), Arrays.asList(), registered(folder,
                "{\"method\":\"POST\",\"path\":\"/orders/admin\",\"selectors\":[\"action=cancel\"]}"));
        assertThat(table.all().stream().filter(route -> "POST /orders/admin".equals(route.key())).findFirst()
                .map(Route::getFields).orElseThrow(IllegalStateException::new)).containsEntry("action", "cancel");
    }

    @Test
    void sendsARouteForAnyMethodAsAGetOnlyWhereNoPageNamesItsPath(@TempDir final Path folder) throws IOException {
        final RouteTable table = RouteTable.seeded(settings(""), Arrays.asList(LOGIN), registered(folder,
                "{\"method\":\"*\",\"path\":\"/login.do\",\"fields\":[\"user\"]}",
                "{\"method\":\"*\",\"path\":\"/orders.do\"}"));
        table.add(new Route("POST", URI.create("http://localhost:8080/orders.do").toURL()));
        assertThat(table.all().stream().map(route -> route.key() + " " + route.getFields().keySet())
                .collect(Collectors.toList())).containsExactlyInAnyOrder("GET / []", "GET /login.html []",
                "POST /login.do [user]", "GET /login.do []", "POST /orders.do []");
    }

    @Test
    void sendsAJsonObjectToARouteWhoseHandlerReadsOneAndItsOtherFieldsInTheQuery(@TempDir final Path folder)
            throws IOException {
        final RouteTable table = RouteTable.seeded(settings(""), Arrays.asList(), registered(folder,
                "{\"method\":\"PUT\",\"path\":\"/orders/{id}/note\",\"fields\":[\"notify\"],\"json_body\":true,"
                        + "\"body_fields\":[\"priority\",\"text\"]}"));
        final Route note = table.all().stream().filter(route -> "PUT /orders/1/note".equals(route.key())).findFirst()
                .orElseThrow(IllegalStateException::new);
        final Map<String, String> values = new LinkedHashMap<>();
        values.put("notify", "true");
        values.put("text", "Leave at the door");
        final Sent sent = Requests.of(note, values);
        assertAll(
                () -> assertThat(sent.getContentType()).isEqualTo("application/json"),
                () -> assertThat(sent.getBody()).isEqualTo("{\"text\":\"Leave at the door\"}"),
                () -> assertThat(sent.getUrl().getQuery()).isEqualTo("notify=true"));
    }

    @Test
    void postsTheLoginTheSettingsHoldBeforeAnyRegisteredRoute(@TempDir final Path folder) throws IOException {
        final RouteTable table = RouteTable.seeded(settings(", \"values\": {\"username\": \"admin\", \"password\":"
                + " \"admin\"}, \"login\": {\"path\": \"/api/authentication\", \"fields\": [\"username\","
                + " \"password\"]}"), Arrays.asList(), registered(folder,
                "{\"method\":\"GET\",\"path\":\"/api/users\",\"fields\":[\"page\"]}"));
        final Route login = table.next(ignoredRoute -> true);
        assertAll(
                () -> assertThat(login.key()).isEqualTo("POST /api/authentication"),
                () -> assertThat(Requests.of(login, settings("").getValues()).getContentType())
                        .isEqualTo("application/x-www-form-urlencoded"));
    }

    @Test
    void triesALoginFormBeforeARegisteredRouteWithTheSameFields(@TempDir final Path folder) throws IOException {
        final RouteTable table = RouteTable.seeded(settings(", \"values\": {\"user\": \"admin\"}"),
                Arrays.asList(LOGIN), registered(folder,
                        "{\"method\":\"POST\",\"path\":\"/login_bak.do\",\"fields\":[\"user\"]}",
                        "{\"framework\":\"servlet\",\"method\":\"*\",\"path\":\"*.do\"}"));
        assertThat(table.next(ignoredRoute -> true).key()).isEqualTo("POST /login.do");
    }

    @Test
    void sendsEachRouteWithItsOwnMethodAndABodyOnlyIfItsMethodSendsOne(@TempDir final Path folder)
            throws IOException {
        final Path routes = folder.resolve("calls-routes.jsonl");
        Files.write(routes, Arrays.asList(line("POST", "/management/loggers/{name}"),
                line("GET", "/management/loggers/{name}"), line("DELETE", "/management/caches")),
                StandardCharsets.UTF_8);
        final Map<String, String> values = Collections.singletonMap("name", "orders");
        final List<String> sent = RegisteredRoute.read(routes.toFile(), Urls.of("http://localhost:8080/")).stream()
                .map(registered -> Requests.of(registered, Collections.emptySet()))
                .map(route -> shown(route, values)).collect(Collectors.toList());

        assertThat(sent).containsExactly("POST /management/loggers/orders application/json {}",
                "GET /management/loggers/orders  ", "DELETE /management/caches  ");
    }

    private static String line(final String method, final String path) {
        return String.format(Locale.ROOT, "{\"framework\":\"spring-mvc\",\"method\":\"%s\",\"path\":\"%s\",\"handler\":"
                + "\"%s\",\"json_body\":true}", method, path, ACTUATOR_HANDLER);
    }

    private static String shown(final Route route, final Map<String, String> values) {
        try {
            final Sent sent = Requests.of(route, values);
            return String.join(" ", sent.getMethod(), sent.getUrl().getPath(), sent.getContentType(), sent.getBody());
        } catch (IOException unsendable) {
            throw new IllegalStateException(unsendable);
        }
    }
}
