package io.github.fiftieshousewife.airgap.testbench.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RouteHandlersTest {

    @Test
    @DisplayName("A route the API document names with variables in braces finds the handler the routes file holds")
    void findsTheHandlerOfADocumentsRoute(@TempDir final Path folder) throws IOException {
        final File report = folder.resolve("calls.jsonl").toFile();
        Files.write(RegisteredRoute.fileFor(report).toPath(), Arrays.asList(
                "{\"method\":\"POST\",\"path\":\"/clients/{clientId}/notes\",\"handler\":\"org.example.Notes.add\"}",
                "{\"method\":\"POST\",\"path\":\"/loans\"}"), StandardCharsets.UTF_8);
        final RouteHandlers handlers = RouteHandlers.of(RegisteredRoute.read(RegisteredRoute.fileFor(report),
                URI.create("http://localhost:8080/app/").toURL()));
        assertAll(
                () -> assertThat(handlers.of("POST /app/clients/{clientId}/notes")).contains("org.example.Notes.add"),
                () -> assertThat(handlers.of("POST /app/loans")).isEmpty(),
                () -> assertThat(handlers.of("GET /app/clients/{clientId}/notes")).isEmpty(),
                () -> assertThat(RouteHandlers.NONE.isEmpty()).isTrue());
    }
}
