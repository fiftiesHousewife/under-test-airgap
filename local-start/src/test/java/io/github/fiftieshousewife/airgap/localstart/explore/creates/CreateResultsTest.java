package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.NotTaken;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each create's end, with its tries, as a console line and a line of explore-results.jsonl
class CreateResultsTest {

    // Shown as each ends, the start every create's address shares left out; a 2xx whose table isn't known says so, as
    // the creates under it can't run
    @Test
    void showsHowEachCreateEndedWithItsTries() {
        final List<String> rows = new ArrayList<>();
        results(new Progress() {
            @Override
            public void row(final String text) {
                rows.add(text);
            }
        });
        assertThat(rows).containsExactly(
                "  succeeded POST /loans                                        2 requests  loans",
                "  failed    POST /charges                                      1 request   Charge type is closed",
                "  not sent  POST /payments                                     0 requests  POST /api/loans",
                "  succeeded POST /fees                                         0 requests  in no table its SQL shows,"
                        + " so no create under it can run");
    }

    @Test
    void writesHowEachCreateEndedAsALineOfJson(@TempDir final Path folder) throws IOException {
        results(Progress.NONE).write(folder.toFile());
        assertThat(Files.readAllLines(folder.resolve(CreateResults.FILE), StandardCharsets.UTF_8)).containsExactly(
                "{\"create\":\"POST /api/loans\",\"ended\":\"succeeded\",\"requests\":2,\"table\":\"loans\","
                        + "\"not_taken\":[\"groupId\"]}",
                "{\"create\":\"POST /api/charges\",\"ended\":\"failed\",\"requests\":1,"
                        + "\"failure\":\"Charge  type\\u000ais closed\"}",
                "{\"create\":\"POST /api/payments\",\"ended\":\"not sent\",\"requests\":0,"
                        + "\"blocked_by\":\"POST /api/loans\"}",
                "{\"create\":\"POST /api/fees\",\"ended\":\"succeeded\",\"requests\":0,\"table\":\"\"}");
    }

    // The tries a run sent, in the comparison, are those its file holds: a create that never ended has no line
    @Test
    void comparesOnlyTheTriesOfCreatesThatEnded(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve(CreateResults.FILE), Collections.singletonList(
                "{\"create\":\"POST /api/loans\",\"ended\":\"succeeded\",\"requests\":5}"), StandardCharsets.UTF_8);
        final CreateResults results = results(Progress.NONE);
        results.tried("POST /api/never-ended");
        assertThat(results.write(folder.toFile())).first().asString()
                .endsWith("this run: 2 of 4 POST endpoints succeeded, from 3 requests");
    }

    private static CreateResults results(final Progress progress) {
        final CreateResults results = new CreateResults();
        results.tried("POST /api/loans");
        results.tried("POST /api/loans");
        results.tried("POST /api/charges");
        final Map<String, Next> ended = new LinkedHashMap<>();
        ended.put("POST /api/loans", Next.made("loans").withNotTaken(Collections.singletonList(
                new NotTaken("groupId", "4", "The parameter groupId is not supported."))));
        ended.put("POST /api/charges", Next.stopped("Charge  type\nis closed"));
        ended.put("POST /api/payments", Next.blocked("POST /api/loans"));
        ended.put("POST /api/fees", Next.made(null));
        results.ended(ended, progress);
        return results;
    }

    // The bar moves as each level of creates ends, with how many ended each way so far
    @Test
    void movesTheCreatesBarAsEachLevelEnds() {
        final List<String> bars = new ArrayList<>();
        final CreateResults results = new CreateResults();
        results.expecting(List.of(post("/api/loans"), post("/api/clients"), post("/api/charges"), post("/api/fees"),
                operation("GET", "/api/loans")));
        results.ended(Collections.singletonMap("POST /api/loans", Next.made("loans")), barsInto(bars));
        assertThat(bars).containsExactly("creates 0.25 pass 1: 1 of 4 POST endpoints ended: 1 succeeded (1 create)");
    }

    // A create run only to make a fresh row for a route, its path ending in a parameter, is shown but not counted, so
    // the bar stays within the document's creates
    @Test
    void leavesACreateRunForAFreshRowOutOfTheBar() {
        final List<String> bars = new ArrayList<>();
        final CreateResults results = new CreateResults();
        results.expecting(List.of(post("/api/loans")));
        results.ended(Collections.singletonMap("POST /api/loans", Next.made("loans")), Progress.NONE);
        results.ended(Collections.singletonMap("POST /api/accounts/{type}", Next.stopped("No such type")),
                barsInto(bars));
        assertThat(bars).containsExactly("creates 1.00 pass 1: 1 of 1 POST endpoints ended: 1 succeeded (1 create)");
    }

    // A create run again, to make a fresh row for a route that changes one, keeps its first end and its tries
    @Test
    void keepsTheFirstEndOfACreateRunAgain(@TempDir final Path folder) throws IOException {
        final List<String> rows = new ArrayList<>();
        final CreateResults results = new CreateResults();
        results.tried("POST /api/loans");
        results.ended(Collections.singletonMap("POST /api/loans", Next.made("loans")), Progress.NONE);
        results.tried("POST /api/loans");
        results.ended(Collections.singletonMap("POST /api/loans", Next.stopped("Name taken")), new Progress() {
            @Override
            public void row(final String text) {
                rows.add(text);
            }
        });
        results.write(folder.toFile());
        final List<String> written = Files.readAllLines(folder.resolve(CreateResults.FILE), StandardCharsets.UTF_8);
        assertAll(() -> assertThat(rows).isEmpty(), () -> assertThat(written).containsExactly(
                "{\"create\":\"POST /api/loans\",\"ended\":\"succeeded\",\"requests\":1,\"table\":\"loans\"}"));
    }

    private static Operation post(final String path) {
        return operation("POST", path);
    }

    private static Operation operation(final String method, final String path) {
        try {
            return Operation.builder().method(method).url(URI.create("http://localhost" + path).toURL()).build();
        } catch (MalformedURLException wrong) {
            throw new IllegalArgumentException(wrong);
        }
    }

    private static Progress barsInto(final List<String> bars) {
        return new Progress() {
            @Override
            public void bar(final String label, final double share, final String text) {
                bars.add(String.format(Locale.ROOT, "%s %.2f %s", label, share, text));
            }
        };
    }
}
