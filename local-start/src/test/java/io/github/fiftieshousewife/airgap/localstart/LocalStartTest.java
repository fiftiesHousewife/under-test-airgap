package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.databases.DatabaseServers;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.servers.RecordedSystems;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.starting.StartResult;
import io.github.fiftieshousewife.airgap.localstart.starting.Starter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The loop, with starts played back: each writes the report lines a real start under the agent would.
@Tag("slow")
@Tag("no-sandbox")
class LocalStartTest {

    private static final String REFUSED_DB = "{\"kind\": \"tcp\", \"target\": \"db.example.invalid:5432\", "
            + "\"outcome\": \"refused\", \"caller\": \"Orders.main(Orders.java:3)\"}";
    private static final StartResult READY = new StartResult(true, null, Collections.<String>emptyList());
    private static final StartResult FAILED = new StartResult(false, 1,
            Collections.singletonList("BeanCreationException"));

    // Each start writes its lines to the report and ends as given.
    static Starter playback(final Path report, final List<List<String>> lines, final List<StartResult> ends) {
        final Iterator<List<String>> each = lines.iterator();
        final Iterator<StartResult> end = ends.iterator();
        return () -> {
            try {
                Files.write(report, String.join("\n", each.next()).getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return end.next();
        };
    }

    static Outcome run(final Path folder, final String settings, final Starter starter)
            throws IOException, InterruptedException {
        return LocalStart.builder().standIns(new StandIns(LocalStartSettings.parse(settings, folder.toFile())))
                .starter(starter).report(folder.resolve("calls.jsonl").toFile())
                .profile(folder.resolve("local/application-local.properties").toFile()).maxStarts(3).build().run();
    }

    @Test
    void finishesOnceEachSystemReachedHasItsStandIn(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final String settings = StandInsSettings.SETTINGS.replace("\"settings\": [\"spring.datasource.url\"],", "");
        final Starter starts = playback(folder.resolve("calls.jsonl"), Arrays.asList(
                Arrays.asList(REFUSED_DB.replace("}", ", \"setting\": {\"name\": \"spring.datasource.url\"}}")),
                Collections.<String>emptyList()), Arrays.asList(FAILED, READY));
        final Outcome outcome = run(folder, settings, starts);
        final String profile = new String(Files.readAllBytes(folder.resolve("local/application-local.properties")),
                StandardCharsets.UTF_8);

        assertAll(
                () -> assertThat(outcome.isFinished()).isTrue(),
                () -> assertThat(outcome.getStarts()).hasSize(2),
                () -> assertThat(profile).contains("# stands in for system orders\nspring.datasource.url=jdbc:h2:mem:"
                        + "orders\n", "database=h2"));
    }

    @Test
    void stopsWhenAStandInDoesntTakeAStartFailsQuietlyOrStartsRunOut(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final Path report = folder.resolve("calls.jsonl");
        final List<String> db = Collections.singletonList(REFUSED_DB);
        final Outcome again = run(folder, StandInsSettings.SETTINGS, playback(report, Arrays.asList(db, db),
                Arrays.asList(FAILED, FAILED)));
        final Outcome quiet = run(folder, "{}", playback(report, Collections.singletonList(
                Collections.<String>emptyList()), Collections.singletonList(FAILED)));
        final Outcome person = run(folder, "{}", playback(report, Collections.singletonList(db),
                Collections.singletonList(FAILED)));

        assertAll(
                () -> assertThat(again.getMessage()).startsWith("stopped: still refused after its stand-in"),
                () -> assertThat(again.getStarts()).as("the list's systems are stood in for first").hasSize(1),
                () -> assertThat(quiet.getMessage()).contains("no refused call", "BeanCreationException"),
                () -> assertThat(person.getMessage()).contains("for a person", "Orders.main(Orders.java:3)"),
                () -> assertThat(person.isFinished()).isFalse());
    }

    @Test
    void saysWhyAStandInForAnEnvironmentVariableDidntTake(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final Path report = folder.resolve("calls.jsonl");
        final List<String> db = Collections.singletonList(REFUSED_DB.replace("}",
                ", \"setting\": {\"name\": \"POSTGRES_URL\"}}"));
        final String settings = StandInsSettings.SETTINGS.replace("\"settings\": [\"spring.datasource.url\"],", "");

        final Outcome outcome = run(folder, settings, playback(report, Arrays.asList(db, db),
                Arrays.asList(FAILED, FAILED)));

        assertThat(outcome.getMessage()).contains("POSTGRES_URL, is an environment variable");
    }

    @Test
    void stopsAfterTheMostStartsAllowed(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final Path report = folder.resolve("calls.jsonl");
        final String settings = "{\"systems\": [" + "{\"id\": \"a\", \"addresses\": [\"a.example.invalid\"], "
                + "\"approach\": \"x\", \"value\": \"v\"}, {\"id\": \"b\", \"addresses\": [\"b.example.invalid\"], "
                + "\"approach\": \"x\", \"value\": \"v\"}, {\"id\": \"c\", \"addresses\": [\"c.example.invalid\"], "
                + "\"approach\": \"x\", \"value\": \"v\"}]}";
        final List<List<String>> eachNew = Arrays.asList(lookup("a"), lookup("b"), lookup("c"));

        final Outcome outcome = run(folder, settings, playback(report, eachNew, Arrays.asList(FAILED, FAILED, FAILED)));

        assertThat(outcome.getMessage()).isEqualTo("stopped: still refusing calls after 3 starts");
    }

    private static List<String> lookup(final String host) {
        return Collections.singletonList("{\"kind\": \"host-lookup\", \"target\": \"" + host + ".example.invalid\", "
                + "\"outcome\": \"refused\", \"setting\": {\"name\": \"" + host + ".url\"}}");
    }

    // A start that fails after asking a stand-in server for what it has no answer to: the loop names the request.
    @Test
    void namesTheRequestsAStandInServerHadNoAnswerFor(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final LocalStartSettings settings = LocalStartSettings.parse(RecordedSystems.SETTINGS, folder.toFile());
        try (StandInServers servers = StandInServers.start(settings, Fixtures.of(folder.toFile(), null))) {
            final Starter asks = () -> {
                Files.write(folder.resolve("calls.jsonl"), new byte[0]);
                RecordedSystems.answer(servers.address("rates") + "/api/rates", "GET");
                return FAILED;
            };
            final Outcome outcome = LocalStart.builder()
                    .standIns(new StandIns(settings, servers, DatabaseServers.none())).starter(asks)
                    .report(folder.resolve("calls.jsonl").toFile())
                    .profile(folder.resolve("local/application-local.properties").toFile()).maxStarts(1).build().run();
            assertThat(outcome.getMessage()).contains("the start failed with no refused call",
                    "testing/airgap-stand-ins, in a file named for its system", "rates: GET /api/rates");
        }
    }
}
