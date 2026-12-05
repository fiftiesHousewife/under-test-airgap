package io.github.fiftieshousewife.airgap.localstart.playwright;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlaywrightTestsTest {

    // Two behaviours: a GET with a value in its query, and a POST with a date and a given value in its form
    private static Path writeBehaviours(final Path folder) throws IOException {
        final Path behaviours = folder.resolve("behaviours.json");
        Files.write(behaviours, ("{\"behaviours\": [\n"
                + "{\"method\":\"GET\",\"address\":\"/owners\",\"values\":{\"lastName\":\"O'Hara\"},\"given\":[],"
                + "\"status\":200,\"ended_at\":\"/owners?lastName=O%27Hara\",\"statements\":[]},\n"
                + "{\"method\":\"POST\",\"address\":\"/login\",\"values\":{\"visitDate\":\"{today+1}\"},"
                + "\"given\":[\"password\"],\"status\":200,\"ended_at\":\"/\",\"statements\":[]}\n]}")
                .getBytes(StandardCharsets.UTF_8));
        return behaviours;
    }

    @Test
    void writesATestForEachBehaviourInOrderWithItsValuesItsStatusAndWhereItEnded(@TempDir final Path folder)
            throws IOException {
        final File written = PlaywrightTests.write(writeBehaviours(folder).toFile(), "http://localhost:8080",
                folder.resolve("playwright").toFile());
        final String source = new String(Files.readAllBytes(written.toPath()), StandardCharsets.UTF_8);
        assertAll(
                () -> assertThat(written.getName()).isEqualTo("ApplicationBehavioursTest.java"),
                () -> assertThat(source).contains("System.getProperty(\"airgap.base\", \"http://localhost:8080\")",
                        "@Order(1)\n    void behaviour001_get_owners() {",
                        "request.fetch(\"/owners\", RequestOptions.create().setMethod(\"GET\")"
                                + ".setQueryParam(\"lastName\", \"O'Hara\"));",
                        "assertEquals(\"/owners?lastName=O%27Hara\", endedAt(response));",
                        "replaceFirst(\"(?i);jsessionid=[^/]*\", \"\")",
                        "@Order(2)\n    void behaviour002_post_login() {",
                        ".setForm(FormData.create().set(\"visitDate\", date(1)).set(\"password\","
                                + " value(\"password\"))));"),
                () -> assertThat(source).doesNotContain("the kept user's"),
                () -> assertThat(PlaywrightTests.write(folder.resolve("none.json").toFile(), "http://x",
                        folder.toFile())).isNull());
    }

    @Test
    void launchesTheApplicationThroughItsComponentForTestingInItsPackage(@TempDir final Path folder)
            throws IOException {
        final String source = PlaywrightTests.launching(writeBehaviours(folder).toFile(), "http://localhost:8080/app",
                "org.example.ShopApplication");
        assertAll(
                () -> assertThat(source).startsWith("package org.example;\n").contains(
                        "application = ShopApplicationForTesting.start();",
                        "getProperty(\"local.server.port\") + \"/app\";", "application.close();",
                        "void behaviour001_get_owners() {"),
                () -> assertThat(PlaywrightTests.launching(folder.resolve("none.json").toFile(), "http://x",
                        "A")).isNull());
    }
}
