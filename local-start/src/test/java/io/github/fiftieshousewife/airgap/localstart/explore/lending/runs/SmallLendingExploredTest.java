package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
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
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// The explorer on a small lending API: each route that reads or deletes a loan needs a loan its creates made, and
// the route by external id needs a loan with one: the newest loan the creates made is given the external id the
// read looked up, or the create's coverage chop makes one once it has found the field that breaks a rule beside the
// others
@Tag("no-sandbox")
@Timeout(300)
class SmallLendingExploredTest {

    @TempDir
    static Path folder;

    private static final Map<String, List<String>> TRIES = new TreeMap<>();
    private static final Map<String, List<Integer>> SENT_AT = new TreeMap<>();
    private static final List<Map<?, ?>> LINES = new ArrayList<>();
    private static final String UNSERVED = "GET /api/internal/loans/{loanId}/audit";

    @BeforeAll
    static void explore() throws IOException, InterruptedException {
        final List<Map<?, ?>> tries = LendingDatabase.explored(new SmallLending(), folder);
        LINES.addAll(tries);
        tries.forEach(line -> TRIES.computeIfAbsent(String.format(Locale.ROOT, "%s %s", line.get("method"),
                line.get("path")), ignoredRoute -> new ArrayList<>()).add(String.format(Locale.ROOT, "%d %s",
                ((Number) line.get("status")).intValue(), line.get("ended_at"))));
        tries.forEach(line -> SENT_AT.computeIfAbsent(String.format(Locale.ROOT, "%s %s", line.get("method"),
                line.get("path")), ignoredRoute -> new ArrayList<>()).add(SENT_AT.values().stream()
                .mapToInt(List::size).sum()));
    }

    // The creates run first, in the order of the tables (see SmallLendingCreatesTest), so the working-capital product,
    // whose bucket comes back as an example two fields share, is made too; and the delete removes a loan made for it,
    // so the charge's actions still find theirs
    @Test
    void everyRouteServedGetsA2xx() {
        final List<String> without = new ArrayList<>(List.of(UNSERVED, CreatesOnLending.WAITING_FOR_COMPARED_VALUES,
                CreatesOnLending.WAITING_FOR_VALUES_FROM_DATA));
        without.addAll(CreatesOnLending.SERVED_WITH_TWO_FACTOR);
        assertThat(TRIES.entrySet().stream().filter(route -> route.getValue().stream().noneMatch(Tries::isSuccess))
                .map(Map.Entry::getKey).collect(Collectors.toList())).as("every try, by route: %s", TRIES)
                .containsExactlyInAnyOrderElementsOf(without);
    }

    // The search, once made, is sent with only its required fields, none: its report divides by zero on the loans the
    // run made, and the log keeps the exception with its cause, a calculation that should have succeeded
    @Test
    void keepsTheServerErrorTheRequiredFieldsAloneMetWithItsCause() {
        assertThat(LINES).filteredOn(line -> "/api/search/advance".equals(line.get("path")))
                .extracting(line -> String.valueOf(line.get("thrown")))
                .anyMatch(thrown -> thrown.contains("Division by zero")
                        && thrown.contains("should respond with a 2xx"));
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

    // The creates run before every other try, those under an id once the rows their paths name are made: a loan's
    // charge is made on a loan the loan's create made, before any loan is read
    @Test
    void makesACreateUnderAnIdOnARowItsParentMadeBeforeAnyRead() {
        final List<String> charges = TRIES.get("POST /api/loans/{loanId}/charges");
        assertThat(SENT_AT.get("POST /api/loans/{loanId}/charges").get(charges.indexOf(charges.stream()
                .filter(Tries::isSuccess).findFirst().orElse("")))).as("tries: %s", charges)
                .isLessThan(SENT_AT.get("GET /api/loans/{loanId}").get(0));
    }

    // A delete removes a row made for it by its collection's create, not the first loan, which other routes use
    @Test
    void deletesARowMadeForIt() {
        assertThat(TRIES.get("DELETE /api/loans/{loanId}")).isNotEmpty().noneMatch(tried -> tried.endsWith("/1"));
    }

    // A delete removes a row other routes may need, so once it has its 2xx it isn't sent again
    @Test
    void sendsADeleteNoMoreOnceItHasA2xx() {
        assertThat(Tries.afterTheFirstSuccess(TRIES.get("DELETE /api/loans/{loanId}"))).isEmpty();
    }

    // The loan create's document lists fields the application doesn't take: one at all, one beside another. The
    // creates leave out an optional field until a failure asks for it, so a third the application rejects, the
    // buy-down fee's type, is never sent
    @Test
    void listsTheFieldsTheDocumentHasThatTheApplicationRejects() throws IOException {
        final List<?> rejected = (List<?>) ((Map<?, ?>) summary().get("document_rejections")).get("POST /api/loans");
        assertThat(rejected.stream().map(each -> String.format(Locale.ROOT, "%s beside %s",
                ((Map<?, ?>) ((Map<?, ?>) each).get("fields")).keySet(),
                ((Map<?, ?>) ((Map<?, ?>) each).get("beside")).keySet()))).containsExactlyInAnyOrder(
                "[groupId] beside []", "[fixedLength] beside [fixedPrincipalPercentage]");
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
