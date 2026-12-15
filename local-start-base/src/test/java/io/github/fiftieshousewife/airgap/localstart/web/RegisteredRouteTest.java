package io.github.fiftieshousewife.airgap.localstart.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The agent's routes, beside a start's report, as requests: a path variable given 1, any method sent as a GET, fields
// given no value, a selecting parameter given its value and a negated one left out; a wildcard path, a line cut off
// and a missing file give nothing. Each is sent below the application's context path.
class RegisteredRouteTest {

    private static List<String> sent(final Path folder, final String... lines) throws IOException {
        return sent(folder, URI.create("http://localhost:8080/").toURL(), lines);
    }

    private static List<String> sent(final Path folder, final URL root, final String... lines) throws IOException {
        final File report = folder.resolve("calls.jsonl").toFile();
        Files.write(RegisteredRoute.fileFor(report).toPath(), Arrays.asList(lines), StandardCharsets.UTF_8);
        return RegisteredRoute.read(RegisteredRoute.fileFor(report), root).stream()
                .map(route -> route.getMethod() + " " + route.getUrl() + " " + route.getFields())
                .collect(Collectors.toList());
    }

    @Test
    void readsEachRouteAsARequestToSend(@TempDir final Path folder) throws IOException {
        assertThat(sent(folder,
                "{\"method\":\"GET\",\"path\":\"/owners/{id}/pets/{petId:\\\\d+}\"}",
                "{\"method\":\"*\",\"path\":\"/legacy.do\"}",
                "{\"method\":\"POST\",\"path\":\"/orders/admin\",\"fields\":[\"id\"],"
                        + "\"selectors\":[\"action=cancel\",\"confirm\",\"!dryRun\"]}",
                "{\"method\":\"GET\",\"path\":\"/static/**\"}",
                "{\"method\":\"GET\",\"pa")).containsExactly(
                "GET http://localhost:8080/owners/1/pets/1 {}",
                "GET http://localhost:8080/legacy.do {}",
                "POST http://localhost:8080/orders/admin {id=, action=cancel, confirm=}");
    }

    @Test
    void sendsEachRouteBelowTheApplicationsContextPath(@TempDir final Path folder) throws IOException {
        assertThat(sent(folder, Urls.root(URI.create("http://localhost:8080/shop").toURL()),
                "{\"method\":\"GET\",\"path\":\"/orders\"}"))
                .containsExactly("GET http://localhost:8080/shop/orders {}");
    }

    @Test
    void readsNothingWithoutAFile(@TempDir final Path folder) throws IOException {
        final URL root = URI.create("http://localhost:8080/").toURL();
        assertAll(
                () -> assertThat(RegisteredRoute.read(null, root)).isEmpty(),
                () -> assertThat(RegisteredRoute.read(folder.resolve("none.jsonl").toFile(), root)).isEmpty(),
                () -> assertThat(RegisteredRoute.fileFor(new File(folder.toFile(), "start")))
                        .hasName("start-routes.jsonl"));
    }
}
