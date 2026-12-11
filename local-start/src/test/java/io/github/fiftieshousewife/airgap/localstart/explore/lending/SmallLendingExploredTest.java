package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import io.github.fiftieshousewife.airgap.localstart.explore.TestApplications;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

// The explorer on a small lending API: each route that reads or deletes a loan needs a loan its creates made, and
// the route by external id needs a loan made with one
@Tag("no-sandbox")
@Timeout(300)
class SmallLendingExploredTest {

    @TempDir
    static Path folder;

    private static final Map<String, List<String>> TRIES = new TreeMap<>();
    private static final Map<String, List<Integer>> SENT_AT = new TreeMap<>();
    private static final String UNSERVED = "GET /api/internal/loans/{loanId}/audit";

    @BeforeAll
    static void explore() throws IOException, InterruptedException {
        TestApplications.explore(folder, null, new SmallLending());
        Files.readAllLines(folder.resolve("explore.jsonl"), StandardCharsets.UTF_8).stream()
                .map(line -> (Map<?, ?>) JsonText.parse(line)).filter(line -> line.containsKey("status"))
                .forEach(line -> TRIES.computeIfAbsent(String.format(Locale.ROOT, "%s %s", line.get("method"),
                        line.get("path")), route -> new ArrayList<>()).add(String.format(Locale.ROOT, "%d %s",
                        ((Number) line.get("status")).intValue(), line.get("ended_at"))));
        final List<String> order = Files.readAllLines(folder.resolve("explore.jsonl"), StandardCharsets.UTF_8);
        order.stream().map(line -> (Map<?, ?>) JsonText.parse(line)).filter(line -> line.containsKey("status"))
                .forEach(line -> SENT_AT.computeIfAbsent(String.format(Locale.ROOT, "%s %s", line.get("method"),
                        line.get("path")), route -> new ArrayList<>()).add(SENT_AT.values().stream()
                        .mapToInt(List::size).sum()));
    }

    @Test
    void everyRouteServedGetsA2xx() {
        assertThat(TRIES.entrySet().stream().filter(route -> route.getValue().stream().noneMatch(Tries::isSuccess))
                .map(Map.Entry::getKey).collect(Collectors.toList())).as("every try, by route: %s", TRIES)
                .containsExactly(UNSERVED);
    }

    // The document lists a route the application doesn't serve: each try gets a 404 that runs no SQL
    @Test
    void triesARouteNotServedAFewTimesOnly() {
        assertThat(TRIES.get(UNSERVED)).hasSizeLessThanOrEqualTo(3);
    }

    // The originator's lookup of the channel it was sent finds no row, and no route makes one; the 404 has it sent
    // without that field next, so it doesn't wait for a row
    @Test
    void sendsACreateWithoutAFieldWhoseLookupFoundNoRowWithoutWaiting() {
        final List<String> tries = TRIES.get("POST /api/originators");
        final int first = tries.indexOf(tries.stream().filter(Tries::isSuccess).findFirst().orElse(""));
        final List<Integer> at = SENT_AT.get("POST /api/originators");
        assertThat(first < 0 ? Integer.MAX_VALUE : at.get(first) - at.get(0)).as("sent at %s: %s", at, tries)
                .isLessThan(10);
    }

    // A delete removes a row other routes may need, so once it has its 2xx it isn't sent again
    @Test
    void sendsADeleteNoMoreOnceItHasA2xx() {
        assertThat(Tries.afterTheFirstSuccess(TRIES.get("DELETE /api/loans/{loanId}"))).isEmpty();
    }

    // The loan create's document lists fields the application doesn't take: one at all, one beside another
    @Test
    void listsTheFieldsTheDocumentHasThatTheApplicationRejects() throws IOException {
        final List<?> rejected = (List<?>) ((Map<?, ?>) summary().get("document_rejections")).get("POST /api/loans");
        assertThat(rejected.stream().map(each -> String.format(Locale.ROOT, "%s beside %s",
                ((Map<?, ?>) ((Map<?, ?>) each).get("fields")).keySet(),
                ((Map<?, ?>) ((Map<?, ?>) each).get("beside")).keySet()))).containsExactlyInAnyOrder(
                "[buyDownFeeType] beside []", "[fixedLength] beside [fixedPrincipalPercentage]");
    }

    private static Map<?, ?> summary() throws IOException {
        return Files.readAllLines(folder.resolve("explore.jsonl"), StandardCharsets.UTF_8).stream()
                .filter(line -> line.startsWith("{\"summary\"")).map(line -> (Map<?, ?>) ((Map<?, ?>)
                        JsonText.parse(line)).get("summary")).findFirst().orElseThrow(IllegalStateException::new);
    }

    // Each try as its status and address, such as "404 /api/loans/1"
    private static final class Tries {

        private Tries() {
        }

        static boolean isSuccess(final String tried) {
            return tried.startsWith("2");
        }

        static List<String> afterTheFirstSuccess(final List<String> tries) {
            final int first = tries.stream().filter(Tries::isSuccess).findFirst().map(tries::indexOf).orElse(-1);
            return first < 0 ? Collections.emptyList() : tries.subList(first + 1, tries.size());
        }
    }
}
