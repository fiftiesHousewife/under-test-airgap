package io.github.fiftieshousewife.airgap.agent.jvmsettings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JvmSettingsTest {

    @TempDir
    Path folder;

    @BeforeEach
    void open() {
        JvmSettings.open(folder.resolve("calls.jsonl"), "test-bench");
    }

    private List<String> lines() throws IOException {
        return Files.readAllLines(folder.resolve("calls-jvm-settings.jsonl"), StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("The settings are written as the first request ends, and again only once they change")
    void writesTheSettingsWhenTheyChange() throws IOException {
        final Locale before = Locale.getDefault();
        try {
            Locale.setDefault(Locale.US);
            JvmSettings.ended("s1");
            JvmSettings.ended("s2");
            Locale.setDefault(Locale.FRANCE);
            JvmSettings.ended("s3");
        } finally {
            Locale.setDefault(before);
        }
        final List<String> written = lines();
        assertAll(
                () -> assertThat(written).hasSize(2),
                () -> assertThat(written.get(0))
                        .startsWith("{\"id\":\"s1\",\"locale\":\"en-US\",\"formatLocale\":\"en-US\""),
                () -> assertThat(written.get(1)).startsWith("{\"id\":\"s3\",\"locale\":\"fr-FR\""));
    }

    @Test
    @SuppressFBWarnings(value = "HARD_CODE_PASSWORD", justification = "A made-up secret the settings must hide")
    @DisplayName("A property named as a secret, or holding credentials, is listed as hidden, with no value")
    void hidesSecrets() {
        final Properties all = new Properties();
        all.setProperty("db.password", "hunter2");
        all.setProperty("db.url", "postgres://user:hunter2@192.0.2.1/x");
        all.setProperty("user.language", "en");
        assertThat(SettingsLine.properties(all).toString())
                .doesNotContain("hunter2")
                .contains("\"name\":\"db.password\",\"hidden\":true", "\"name\":\"db.url\",\"hidden\":true",
                        "\"name\":\"user.language\",\"value\":\"en\"");
    }

    @Test
    @DisplayName("Nothing is written in a run that isn't the test bench's")
    void writesNothingOutsideTheTestBench() {
        JvmSettings.open(folder.resolve("calls.jsonl"), "test");
        JvmSettings.ended("s1");
        assertThat(folder.resolve("calls-jvm-settings.jsonl")).doesNotExist();
    }
}
