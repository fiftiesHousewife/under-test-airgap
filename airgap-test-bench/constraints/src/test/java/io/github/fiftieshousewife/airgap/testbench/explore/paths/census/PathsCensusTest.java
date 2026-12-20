package io.github.fiftieshousewife.airgap.testbench.explore.paths.census;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.calls.Analysed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdicts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Loans;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class PathsCensusTest {

    @Test
    @DisplayName("A census counts the ways, the sites, the conditions by kind and the undecided ways by cause")
    void countsWaysSitesKindsAndCauses() throws AnalyzerException {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("clientId", 5);
        body.put("submittedOn", 30);
        final Map<String, Object> census = PathsCensus.of(Analysed.pathsTo(Loans.class, "create",
                "(Ljava/lang/String;)V"), new Verdicts(body));
        assertThat(census).containsEntry("paths", 5)
                .containsEntry("sites", 5L)
                .containsEntry("undecided", Collections.singletonMap("row not made", 2L));
    }
}
