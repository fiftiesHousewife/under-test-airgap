package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.NotTaken;
import io.github.fiftieshousewife.airgap.testbench.explore.graph.GraphRun;
import io.github.fiftieshousewife.airgap.testbench.explore.graph.GraphSession;
import io.github.fiftieshousewife.airgap.testbench.explore.graph.ReplaySending;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(300)
class GraphRunTest {

    @Test
    void anOfficeSucceedsAlone(@TempDir final Path folder) throws IOException {
        assertEquals(Map.of("POST /api/offices", "succeeded m_office"), ended(folder, "POST /api/offices"));
    }

    @Test
    void aLoansClientItsClientsOfficeAndItsProductAreMadeFirstThroughTheirCreates(@TempDir final Path folder)
            throws IOException {
        final Map<String, String> ended = ended(folder, "POST /api/loans");
        assertAll(
                () -> assertEquals(Map.of("POST /api/loans", "succeeded m_loan"), ended),
                () -> assertEquals(List.of("POST /api/clients: officeId from POST /api/offices",
                        "POST /api/loans: clientId from POST /api/clients",
                        "POST /api/loans: productId from POST /api/loanproducts"), chain(folder, "POST /api/loans")));
    }

    @Test
    @DisplayName("A charge under a loan's id succeeds on a loan made first for the path's variable")
    void aChargesLoanIsMadeFirstForItsPathsVariable(@TempDir final Path folder) throws IOException {
        final Map<String, String> ended = ended(folder, "POST /api/loans/{loanId}/charges");
        assertAll(
                () -> assertEquals(Map.of("POST /api/loans/{loanId}/charges", "succeeded m_loan_charge"), ended),
                () -> assertThat(chain(folder, "POST /api/loans/{loanId}/charges"))
                        .asString()
                        .contains("POST /api/loans/{loanId}/charges: loanId from POST /api/loans"));
    }

    @Test
    @DisplayName("A loan's group, which the document lists and the code doesn't take, is left out and listed")
    void listsTheLoansGroupAsNotTaken(@TempDir final Path folder) throws IOException {
        assertEquals(List.of("groupId"), run(folder, "POST /api/loans").get("POST /api/loans").getNotTaken().stream()
                .map(NotTaken::getField)
                .collect(Collectors.toList()));
    }

    @Test
    @DisplayName("A client's mobile number, whose example the code rejects though it takes another, isn't listed")
    void listsNoMobileNumberThoughItsExampleIsRejected(@TempDir final Path folder) throws IOException {
        assertEquals(List.of(), run(folder, "POST /api/clients").get("POST /api/clients").getNotTaken());
    }

    @Test
    @DisplayName("A session runs a loan again, as for a fresh row, on the classes it read for the first")
    void runsALoanAgainInOneSession(@TempDir final Path folder) throws IOException {
        assertEquals(List.of("succeeded m_loan", "succeeded m_loan"), runs(folder,
                List.of(List.of("POST /api/loans"), List.of("POST /api/loans"))).stream()
                .map(ended -> text(ended.get("POST /api/loans")))
                .collect(Collectors.toList()));
    }

    private static List<?> chain(final Path folder, final String create) throws IOException {
        final List<String> lines = Files.readAllLines(folder.resolve(GraphRun.FILE), StandardCharsets.UTF_8);
        final Map<?, ?> chains = (Map<?, ?>) ((Map<?, ?>) JsonText.parse(lines.get(lines.size() - 1))).get("chains");
        return (List<?>) chains.get(create);
    }

    private static Map<String, String> ended(final Path folder, final String create) throws IOException {
        return run(folder, create).entrySet()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, each -> text(each.getValue()),
                        (first, ignored) -> first, TreeMap::new));
    }

    private static Map<String, Next> run(final Path folder, final String create) throws IOException {
        return runs(folder, List.of(List.of(create))).get(0);
    }

    private static List<Map<String, Next>> runs(final Path folder, final List<List<String>> asked)
            throws IOException {
        try (ServedLendingApi api = ServedLendingApi.in(folder);
                GraphSession session = GraphRun.builder()
                        .app(api.kept())
                        .settings(ExploreSettings.of((Map<?, ?>) JsonText.parse(
                                String.format(Locale.ROOT, "{\"base\":\"%s\"}", api.base()))))
                        .faults(new ServerFaults(folder.toFile(), "graph"))
                        .wire((ignoredCreate, ignoredBody, request) -> ReplaySending.send(request,
                                Collections.emptyMap(), request.getHeaders().get(ServerFaults.ID_HEADER)))
                        .build()
                        .open()) {
            final List<Map<String, Next>> ended = new ArrayList<>();
            for (final List<String> each : asked) {
                ended.add(session.run(each));
            }
            return ended;
        }
    }

    private static String text(final Next next) {
        return String.format(Locale.ROOT, "%s %s", next.getStep().word(), next.getText());
    }
}
