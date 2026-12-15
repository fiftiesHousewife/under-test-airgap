package io.github.fiftieshousewife.airgap.localstart.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The application's API document is the one the settings name, a file in the project or an address on it; else the
// first on its class path; else the first it serves at a usual address below the base; with none, there is nothing to
// call. A document the settings name that isn't one stops the explorer, saying so.
class ApiDocumentsTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.3\", \"paths\": {\"/clients\": {\"get\": {}}}}";

    private final List<URL> asked = new ArrayList<>();

    private ApiDocuments.ApiDocumentsBuilder finder(final Path project) throws IOException {
        final URL base = Urls.of("http://localhost:8080/app/");
        return ApiDocuments.builder().project(project.toFile()).base(base).fetch(url -> {
            asked.add(url);
            return url.getPath().endsWith("/openapi.json") ? DOCUMENT : "";
        });
    }

    @Test
    void findsTheDocumentTheSettingsNameOrOneOnTheClassPathOrServed(@TempDir final Path project) throws IOException {
        Files.write(project.resolve("api.json"), DOCUMENT.getBytes(StandardCharsets.UTF_8));
        final List<Operation> named = finder(project).named("api.json").build().operations();
        final List<Operation> fetched = finder(project).named("/openapi.json").build().operations();
        final List<Operation> kept = finder(project).onClassPath(Collections.singletonList(
                new Resource("static/api.json", DOCUMENT))).build().operations();
        final List<Operation> served = finder(project).build().operations();
        assertAll(
                () -> assertThat(named).extracting(Operation::key).containsExactly("GET /clients"),
                () -> assertThat(fetched).hasSize(1),
                () -> assertThat(kept).hasSize(1),
                () -> assertThat(served).hasSize(1),
                () -> assertThat(asked).extracting(URL::getPath).containsExactly("/openapi.json", "/app/v3/api-docs",
                        "/app/openapi.json"),
                () -> assertThat(ApiDocument.wants("static/billing.json")).isTrue(),
                () -> assertThat(ApiDocument.wants("config/openapi.json")).isTrue(),
                () -> assertThat(ApiDocument.wants("messages.json")).isFalse());
    }

    @Test
    void keepsTheDocumentItFoundAsAFile(@TempDir final Path project) throws IOException {
        final Path kept = project.resolve("api-document.json");
        finder(project).keptAs(kept.toFile()).build().operations();
        assertThat(kept).hasContent(DOCUMENT);
    }

    @Test
    void findsNothingWhereThereIsNone(@TempDir final Path project) throws IOException {
        final ApiDocuments none = ApiDocuments.builder().project(project.toFile()).base(Urls.of("http://localhost/"))
                .fetch(ignoredUrl -> "").build();
        assertThat(none.operations()).isEmpty();
    }

    @Test
    void saysSoWhenTheDocumentTheSettingsNameIsNotOne(@TempDir final Path project) throws IOException {
        Files.write(project.resolve("api.json"), "{}".getBytes(StandardCharsets.UTF_8));
        final ApiDocuments wrong = finder(project).named("api.json").build();
        assertThatThrownBy(wrong::operations).isInstanceOf(IOException.class)
                .hasMessage("explore's openapi names api.json, which isn't an OpenAPI or Swagger document in JSON");
    }
}
