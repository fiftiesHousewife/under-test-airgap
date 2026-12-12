package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import io.github.fiftieshousewife.airgap.localstart.web.RegisteredRoute;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A route the application registered is sent with its own method, and with a body only if its method sends one: a GET
// whose handler, shared with a POST, reads a JSON body is sent none, as Java's HTTP client would send it as a POST,
// and a DELETE no API document describes stays a DELETE
class RegisteredMethodsTest {

    private static final String HANDLER = "org.springframework.boot.webmvc.actuate.endpoint.web"
            + ".AbstractWebMvcEndpointHandlerMapping$OperationHandler.handle";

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
                + "\"%s\",\"json_body\":true}", method, path, HANDLER);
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
