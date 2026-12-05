package io.github.fiftieshousewife.airgap.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.settings.Mode;
import io.github.fiftieshousewife.airgap.agent.settings.SettingsFile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsFileTest {

    static final String EXAMPLE = "# yaml-language-server: $schema=../schema/airgap-settings.schema.json\n"
            + "mode: report\nallow:\n  - target: localhost:8089\n    reason: WireMock standing in for the postcode"
            + " service\n  - target: process:git\n    reason: \"The release notes read the history\"\n"
            + "packages: [com.example.orders., com.example.billing.]\n"
            + "production_profiles: [prod]\nfile_writes: refuse\nwrite_folders:\n  - folder: ~/.m2/repository\n"
            + "    reason: The tests install the library they build\n  - folder: /srv/exports\n    reason: \"The"
            + " export job's own folder\"\n";

    @Test
    void readsTheModeAndTheTargetsItAllows() {
        final SettingsFile file = SettingsFile.read(EXAMPLE);

        assertAll(
                () -> assertThat(file.getMode()).isEqualTo(Mode.REPORT),
                () -> assertThat(file.getAllow()).containsExactly("localhost:8089", "process:git"),
                () -> assertThat(SettingsFile.read("mode: off\n").getMode()).isEqualTo(Mode.OFF),
                () -> assertThat(SettingsFile.read("allow: []\n").getMode()).as("not set").isNull(),
                () -> assertThat(SettingsFile.read("").getAllow()).isEmpty());
    }

    @Test
    void readsTheProjectsOwnPackages() {
        assertAll(
                () -> assertThat(SettingsFile.read(EXAMPLE).getPackages())
                        .containsExactly("com.example.orders.", "com.example.billing."),
                () -> assertThat(SettingsFile.read("").getPackages()).isEmpty());
    }

    @Test
    void readsTheFoldersTestsMayWriteInAndWhetherWritesElsewhereAreRefused() {
        final SettingsFile file = SettingsFile.read(EXAMPLE);

        assertAll(
                () -> assertThat(file.getWriteFolders()).containsExactly("~/.m2/repository", "/srv/exports"),
                () -> assertThat(file.isOn("file_writes")).isTrue(),
                () -> assertThat(SettingsFile.read("file_writes: report\n").isOn("file_writes")).isFalse(),
                () -> assertThat(SettingsFile.read("").isOn("file_writes")).as("reported by default").isFalse(),
                () -> assertThat(SettingsFile.read("native_libraries: refuse\n").isOn("native_libraries")).isTrue(),
                () -> assertThat(SettingsFile.read("").isOn("native_libraries")).as("reported by default")
                        .isFalse(),
                () -> assertThat(SettingsFile.read("").getWriteFolders()).isEmpty());
    }

    @Test
    void readsTheTargetsNeverToBeReached() {
        assertAll(
                () -> assertThat(SettingsFile.read("never: [\"*.prod.example.invalid\", process:kubectl]\n").getNever())
                        .containsExactly("*.prod.example.invalid", "process:kubectl"),
                () -> assertThat(SettingsFile.read("").getNever()).isEmpty());
    }

    @Test
    void recordsSqlOnlyIfTheFileSaysSo() {
        assertAll(
                () -> assertThat(SettingsFile.read("sql: record\n").isOn("sql")).isTrue(),
                () -> assertThat(SettingsFile.read("sql: off\n").isOn("sql")).isFalse(),
                () -> assertThat(SettingsFile.read("").isOn("sql")).as("off by default").isFalse());
    }

    @Test
    void aRunsFileHoldsTheModeTheSettingsFileReadAndWhatIsAllowed(@TempDir final Path folder) throws IOException {
        final Path file = Files.write(folder.resolve("airgap.yaml"), EXAMPLE.getBytes(StandardCharsets.UTF_8));
        final Path report = folder.resolve("out/calls.jsonl");

        RunFile.write(Settings.parse("settings=" + file + ";report=" + report + ";allow=db.example.com:5432"));

        assertAll(
                () -> assertThat(new String(Files.readAllBytes(folder.resolve("out/calls-run.json")),
                        StandardCharsets.UTF_8)).isEqualTo("{\"mode\":\"report\",\"kind\":\"test\",\"settings_file\":"
                        + Json.quote(file.toAbsolutePath().toString()) + ",\"allow\":[\"localhost:8089\","
                        + "\"process:git\",\"db.example.com:5432\"]}\n"),
                () -> assertThat(RunFile.text(Settings.parse("mode=off;settings=" + file)))
                        .startsWith("{\"mode\":\"off\","));
    }
}
