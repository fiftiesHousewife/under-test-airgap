package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.databases.DatabaseServers;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServersTest;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Each refused call gets the stand-in of the system it reached, the system's own settings first, or a reason to stop;
 * configuration fetched while Spring starts is turned off instead. Systems come from the settings and from an
 * external systems list in CALM form.
 */
@Tag("slow")
@Tag("no-sandbox")
public class StandInsTest {

    public static final String SETTINGS = "{\"approach_values\": "
            + "{\"in-process-server\": {\"database\": \"jdbc:h2:mem:{id}\"}},"
            + " \"systems\": [{\"id\": \"orders\", \"addresses\": [\"jdbc:postgresql://db.example.invalid:5432/o\"],"
            + " \"approach\": \"in-process-server\", \"settings\": [\"spring.datasource.url\"],"
            + " \"also\": {\"database\": \"h2\"}},"
            + " {\"id\": \"pricing\", \"addresses\": [\"https://pricing.example.invalid\"]},"
            + " {\"id\": \"mail\", \"addresses\": [\"smtp.example.invalid\"], \"approach\": \"in-process-server\"}]}";

    static RefusedCall call(final Path folder, final String line) throws IOException {
        final Path report = folder.resolve("calls.jsonl");
        Files.write(report, (line + "\n").getBytes(StandardCharsets.UTF_8));
        return RefusedCall.in(report.toFile()).get(0);
    }

    @Test
    void standsInBySystemAndStopsForAPerson(@TempDir final Path folder) throws IOException {
        final StandIns standIns = new StandIns(LocalStartSettings.parse(SETTINGS, folder.toFile()));
        final Decision orders = standIns.decide(call(folder, "{\"kind\": \"tcp\", \"target\": "
                + "\"db.example.invalid:5432\", \"outcome\": \"refused\", \"setting\": {\"name\": \"POSTGRES_URL\"}}"));
        final Map<String, StandIn> settings = orders.getSettings();

        assertAll(
                () -> assertThat(settings.get("spring.datasource.url").getValue()).isEqualTo("jdbc:h2:mem:orders"),
                () -> assertThat(settings).as("the list's setting, not the environment variable").containsOnlyKeys(
                        "spring.datasource.url", "database", "spring.datasource.driver-class-name",
                        "spring.jpa.hibernate.ddl-auto"),
                () -> assertThat(standIns.decide(call(folder, "{\"kind\": \"tcp\", \"target\": \"pricing.example."
                        + "invalid:443\", \"outcome\": \"refused\"}")).getStopReason()).contains("not chosen"),
                () -> assertThat(standIns.decide(call(folder, "{\"kind\": \"tcp\", \"target\": \"x.example.invalid:1\","
                        + " \"outcome\": \"refused\"}")).getStopReason()).contains("isn't in the settings"),
                () -> assertThat(standIns.decide(call(folder, "{\"kind\": \"tcp\", \"target\": \"smtp.example.invalid:"
                        + "25\", \"outcome\": \"refused\"}")).getStopReason()).contains("built in code"),
                () -> assertThat(standIns.firstPass()).containsOnlyKeys("spring.datasource.url", "database",
                        "spring.datasource.driver-class-name", "spring.jpa.hibernate.ddl-auto"));
    }

    @Test
    void stopsWhenTheApproachGivesNoValueForTheKind(@TempDir final Path folder) throws IOException {
        final StandIns standIns = new StandIns(LocalStartSettings.parse(SETTINGS, folder.toFile()));

        assertThat(standIns.decide(call(folder, "{\"kind\": \"tcp\", \"target\": \"smtp.example.invalid:25\", "
                + "\"outcome\": \"refused\", \"setting\": {\"name\": \"spring.mail.host\"}}")).getStopReason())
                .contains("no value for approach");
    }

    @Test
    void turnsOffConfigurationFetchedWhileSpringStarts(@TempDir final Path folder) throws IOException {
        final StandIns standIns = new StandIns(LocalStartSettings.parse("{}", folder.toFile()));
        final Decision vault = standIns.decide(call(folder, "{\"kind\": \"tcp\", \"target\": \"vault.example.invalid:"
                + "8200\", \"outcome\": \"refused\", \"setting\": {\"name\": \"spring.cloud.vault.uri\"}}"));

        assertThat(vault.getSettings().get("spring.cloud.vault.enabled").getValue()).isEqualTo("false");
    }

    @Test
    void readsSystemsFromAnExternalSystemsListInCalmForm(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve("systems.json"), ("{\"nodes\": [{\"unique-id\": \"orders\", \"metadata\": "
                + "{\"under-test\": {\"addresses\": [\"jdbc:postgresql://db.example.invalid:5432/o\"], \"stand-in\": "
                + "{\"approach\": \"in-process-server\", \"local-value\": \"jdbc:h2:mem:o\", \"settings\": "
                + "[\"spring.datasource.url\"]}}}}]}").getBytes(StandardCharsets.UTF_8));
        final LocalStartSettings settings = LocalStartSettings.parse(
                "{\"external_systems_list\": \"systems.json\", \"time_limit\": 30}", folder.toFile());

        assertAll(
                () -> assertThat(new StandIns(settings).firstPass().get("spring.datasource.url").getValue())
                        .isEqualTo("jdbc:h2:mem:o"),
                () -> assertThat(settings.getTimeLimitSeconds()).isEqualTo(30),
                () -> assertThat(settings.getTask()).isEqualTo("bootRun"),
                () -> assertThat(settings.getArguments()).containsExactly("--spring.profiles.active=local",
                        "--server.port=0"));
    }

    @Test
    void pointsARecordedResponsesSystemsSettingAtItsServerWithThePathOfItsAddress(@TempDir final Path root)
            throws IOException {
        final LocalStartSettings settings = LocalStartSettings.parse(StandInServersTest.SETTINGS, root.toFile());
        try (StandInServers servers = StandInServers.start(settings, Fixtures.of(root.toFile(), null))) {
            final StandIns standIns = new StandIns(settings, servers, DatabaseServers.none());
            assertThat(standIns.firstPass().get("rates.url").getValue()).isEqualTo(servers.address("rates") + "/api");
        }
    }
}
