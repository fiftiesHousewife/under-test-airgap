package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreateResults;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(300)
class LendingApiExploredTest {

    @TempDir
    static Path folder;

    private static final String CHARGES = "POST /api/loans/{loanId}/charges";
    private static final String DELETE = "DELETE /api/loans/{loanId}";

    private static ExploredTries tries;

    @BeforeAll
    static void explore() throws IOException, InterruptedException {
        tries = ExploredTries.of(new LendingApi(folder), folder);
    }

    @Test
    void everyCreateSucceedsThroughItsHandlersGraph() throws IOException {
        assertThat(Files.readAllLines(folder.resolve(CreateResults.FILE), StandardCharsets.UTF_8).stream()
                .map(line -> (Map<?, ?>) JsonText.parse(line))
                .collect(Collectors.toMap(line -> String.valueOf(line.get("create")),
                        line -> String.valueOf(line.get("ended")))))
                .containsExactlyInAnyOrderEntriesOf(Map.of("POST /api/offices", "succeeded",
                        "POST /api/clients", "succeeded", "POST /api/loanproducts", "succeeded",
                        "POST /api/loans", "succeeded", CHARGES, "succeeded"));
    }

    @Test
    void everyRouteGetsA2xx() {
        assertThat(tries.routes()
                        .stream()
                        .filter(route -> tries.of(route).stream().noneMatch(ExploredTries::isSuccess)))
                .as("every try, by route: %s", tries)
                .isEmpty();
    }

    @Test
    @DisplayName("A charge under a loan's id succeeds on a loan the loan's create made, before any loan is read")
    void makesACreateUnderAnIdOnARowItsParentMadeBeforeAnyRead() {
        assertThat(tries.firstSuccessAt(CHARGES)).as("tries: %s", tries)
                .isLessThan(tries.firstAt("GET /api/loans/{loanId}"));
    }

    @Test
    @DisplayName("A delete removes a loan made for it, not the first loan, which other routes use")
    void deletesARowMadeForIt() {
        assertThat(tries.of(DELETE)).isNotEmpty().noneMatch(tried -> tried.endsWith("/100"));
    }

    @Test
    void sendsADeleteNoMoreOnceItHasA2xx() {
        assertAll(
                () -> assertThat(tries.of(DELETE)).anyMatch(ExploredTries::isSuccess),
                () -> assertThat(ExploredTries.afterTheFirstSuccess(tries.of(DELETE))).isEmpty());
    }

    @Test
    @DisplayName("The loan's document lists a group the application doesn't take, and no other create's a field")
    void listsTheFieldsTheDocumentHasThatTheApplicationRejects() throws IOException {
        final Map<?, ?> rejections = (Map<?, ?>) tries.summary().get("document_rejections");
        assertAll(
                () -> assertThat(String.valueOf(rejections.keySet())).isEqualTo("[POST /api/loans]"),
                () -> assertThat(((List<?>) rejections.get("POST /api/loans")).stream()
                                .map(each -> String.format(Locale.ROOT, "%s beside %s",
                                        ((Map<?, ?>) ((Map<?, ?>) each).get("fields")).keySet(),
                                        ((Map<?, ?>) ((Map<?, ?>) each).get("beside")).keySet())))
                        .containsExactly("[groupId] beside []"));
    }
}
