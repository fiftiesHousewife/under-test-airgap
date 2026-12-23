package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.graph.GraphRun;
import io.github.fiftieshousewife.airgap.testbench.explore.graph.ReplaySending;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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

    private static Object chain(final Path folder, final String create) throws IOException {
        final List<String> lines = Files.readAllLines(folder.resolve(GraphRun.FILE), StandardCharsets.UTF_8);
        final Map<?, ?> chains = (Map<?, ?>) ((Map<?, ?>) JsonText.parse(lines.get(lines.size() - 1))).get("chains");
        return chains.get(create);
    }

    private static Map<String, String> ended(final Path folder, final String create) throws IOException {
        try (ServedLendingApi api = ServedLendingApi.in(folder)) {
            return GraphRun.builder()
                    .app(api.kept())
                    .settings(ExploreSettings.of((Map<?, ?>) JsonText.parse(
                            String.format(Locale.ROOT, "{\"base\":\"%s\"}", api.base()))))
                    .faults(new ServerFaults(folder.toFile(), "graph"))
                    .wire((ignoredCreate, ignoredBody, request) -> ReplaySending.send(request,
                            Collections.emptyMap(), request.getHeaders().get(ServerFaults.ID_HEADER)))
                    .build()
                    .run(List.of(create))
                    .entrySet()
                    .stream()
                    .collect(Collectors.toMap(Map.Entry::getKey, each -> text(each.getValue()),
                            (first, ignored) -> first, TreeMap::new));
        }
    }

    private static String text(final Next next) {
        return String.format(Locale.ROOT, "%s %s", next.getStep().word(), next.getText());
    }
}
