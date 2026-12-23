package io.github.fiftieshousewife.airgap.testbench.explore.lending.runs;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.lending.SmallLending;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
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

    // Each try as its status and address, such as "404 /api/loans/1"
    private static final class Tries {

        private Tries() {
        }

        static boolean isSuccess(final String tried) {
            return tried.startsWith("2");
        }
    }
}
