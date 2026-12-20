package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.calls.Analysed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Loans;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds.UndecidedCause;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class UndecidedCausesTest {

    @Test
    @DisplayName("A path that reads a row the chain didn't make is undecided because the row isn't made")
    void blamesARowTheChainDidntMake() throws AnalyzerException {
        assertThat(causes(ChainRows.NONE)).containsEntry("client.not.found", Optional.of(UndecidedCause.ROW_NOT_MADE));
    }

    @Test
    @DisplayName("A path decided by the chain's rows has no cause")
    void givesNoCauseForADecidedPath() throws AnalyzerException {
        final ChainRows rows = ChainRows.NONE.with("client", 5, Collections.singletonMap("activatedOn", 20));
        assertThat(causes(rows)).containsEntry("client.not.found", Optional.empty())
                .containsEntry("submitted.before.activation", Optional.empty());
    }

    private static Map<String, Optional<UndecidedCause>> causes(final ChainRows rows) throws AnalyzerException {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("clientId", 5);
        body.put("submittedOn", 30);
        final Verdicts verdicts = new Verdicts(body, rows);
        final Map<String, Optional<UndecidedCause>> causes = new LinkedHashMap<>();
        for (final PathTo path : Analysed.pathsTo(Loans.class, "create", "(Ljava/lang/String;)V")) {
            causes.putIfAbsent(path.getSite().code(), verdicts.causeOf(path));
        }
        return causes;
    }
}
