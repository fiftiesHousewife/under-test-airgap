package io.github.fiftieshousewife.airgap.localstart.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A page's path is served if a framework registered it, by its variables and wildcards under the application's root,
// or it is kept, as a start page is; a catch-all serves nothing; with no registered paths, every path but a static
// file's is served
class RegisteredPathsTest {

    private static RegisteredPaths registered(final Path folder, final String... paths) throws IOException {
        final StringBuilder lines = new StringBuilder();
        for (final String path : paths) {
            lines.append("{\"framework\":\"spring-mvc\",\"method\":\"GET\",\"path\":\"").append(path).append("\"}\n");
        }
        final Path file = folder.resolve("calls-routes.jsonl");
        Files.write(file, lines.toString().getBytes(StandardCharsets.UTF_8));
        return RegisteredPaths.in(file.toFile(), Urls.of("http://localhost:8080/shop/"));
    }

    @Test
    void servesAPathAFrameworkRegisteredUnderTheRoot(@TempDir final Path folder) throws IOException {
        final RegisteredPaths paths = registered(folder, "/owners/{id}", "/content/**", "*.jsp", "/**", "/*");
        paths.keep("/shop/login");
        assertAll(
                () -> assertThat(paths.serves("/shop/owners/7")).isTrue(),
                () -> assertThat(paths.serves("/shop/content/css/main.css")).isTrue(),
                () -> assertThat(paths.serves("/shop/views/owner.jsp")).isTrue(),
                () -> assertThat(paths.serves("/shop/owners/7/edit")).isFalse(),
                () -> assertThat(paths.serves("/shop/app/home/home.html")).isFalse(),
                () -> assertThat(paths.serves("/shop/login")).isTrue());
    }

    @Test
    void servesEveryPathButAStaticFilesWhenNoneAreRegistered(@TempDir final Path folder) throws IOException {
        final RegisteredPaths paths = registered(folder);
        assertAll(
                () -> assertThat(paths.serves("/shop/owners.do")).isTrue(),
                () -> assertThat(paths.serves("/shop/index.html")).isTrue(),
                () -> assertThat(paths.serves("/shop/main.4f2a.js")).isFalse(),
                () -> assertThat(paths.serves("/shop/logo.PNG")).isFalse());
    }
}
