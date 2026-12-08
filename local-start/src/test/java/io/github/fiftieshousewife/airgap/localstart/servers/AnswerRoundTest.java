package io.github.fiftieshousewife.airgap.localstart.servers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// After a failed start, a request a stand-in server had no answer for gets one built from the type the application
// reads it into, from the next start on, written beside the profile for a person; each type is built for once.
@Tag("slow")
@Tag("no-sandbox")
class AnswerRoundTest {

    private static final String RATES = "com.example.Rates";

    // A builder that answers the one type it knows, noting what it was asked for
    private static AnswerBuilder knowingRates(final List<String> asked) {
        return types -> {
            asked.addAll(types);
            return Collections.singletonMap(RATES, new RecordedResponses.Answer(200, "application/json", "{\"a\":1}"));
        };
    }

    // The requests a start noted: one to the server, one elsewhere, and one cut off as the start was stopped
    private static File parsed(final Path folder, final String base) throws IOException {
        return Files.write(folder.resolve("calls-parsed.jsonl"), Arrays.asList(
                "{\"method\":\"GET\",\"url\":\"" + base + "/api/rates?day=1\",\"type\":\"" + RATES + "\"}",
                "{\"method\":\"GET\",\"url\":\"http://elsewhere.example.invalid/x\",\"type\":\"y\"}",
                "{\"method\":\"GET\",\"url\":\"" + base + "/api/cut"), StandardCharsets.UTF_8).toFile();
    }

    private static StandInServers servers(final Path folder) throws IOException {
        return StandInServers.start(LocalStartSettings.parse(StandInServersTest.SETTINGS, folder.toFile()),
                Fixtures.of(folder.toFile(), null));
    }

    @Test
    void servesAnAnswerBuiltFromTheTypeTheApplicationReadsItInto(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final List<String> asked = new ArrayList<>();
        try (StandInServers servers = servers(folder)) {
            final String base = servers.address("rates");
            final AnswerRound round = AnswerRound.builder().servers(servers).answers(knowingRates(asked))
                    .parsed(parsed(folder, base)).folder(folder.toFile()).build();
            final List<String> built = round.build();
            assertAll(
                    () -> assertThat(built).containsExactly("rates: GET /api/rates (" + RATES + ")"),
                    () -> assertThat(asked).containsExactly(RATES),
                    () -> assertThat(StandInServersTest.answer(base + "/api/rates", "GET"))
                            .isEqualTo("200 application/json {\"a\":1}"),
                    () -> assertThat(new String(Files.readAllBytes(folder.resolve("stand-ins/rates.json")),
                            StandardCharsets.UTF_8)).contains("\"path\": \"/api/rates\"", "\"body\": {\"a\":1}"),
                    () -> assertThat(round.build()).as("built for once").isEmpty());
        }
    }

    // The agent named Gson as the reader: the generator is asked for Gson's answer, and the report names it.
    @Test
    void asksForTheAnswerOfTheLibraryTheAgentNamed(@TempDir final Path folder)
            throws IOException, InterruptedException {
        final List<String> asked = new ArrayList<>();
        try (StandInServers servers = servers(folder)) {
            final File parsed = Files.write(folder.resolve("calls-parsed.jsonl"), Collections.singletonList(
                    "{\"method\":\"GET\",\"url\":\"" + servers.address("rates") + "/api/rates\",\"type\":\""
                            + RATES + "\",\"parser\":\"gson\"}"), StandardCharsets.UTF_8).toFile();
            final List<String> built = AnswerRound.builder().servers(servers).answers(types -> {
                asked.addAll(types);
                return Collections.singletonMap("gson\t" + RATES, new RecordedResponses.Answer(200,
                        "application/json", "{}"));
            }).parsed(parsed).folder(folder.toFile()).build().build();
            assertAll(
                    () -> assertThat(asked).containsExactly("gson\t" + RATES),
                    () -> assertThat(built).containsExactly("rates: GET /api/rates (gson: " + RATES + ")"));
        }
    }

    @Test
    void readsNoRequestsWhereThereIsNoFile(@TempDir final Path folder) throws IOException {
        assertAll(
                () -> assertThat(ParsedRequest.read(folder.resolve("none.jsonl").toFile())).isEmpty(),
                () -> assertThat(ParsedRequest.fileFor(folder.resolve("calls.jsonl").toFile()).getName())
                        .isEqualTo("calls-parsed.jsonl"));
    }
}
