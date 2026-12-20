package io.github.fiftieshousewife.airgap.testbench.explore.paths.bodies;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.calls.Analysed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.ChainRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdicts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Parsed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.run.InProcessMethodRuns;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class FailureTraceTest {

    @Test
    @DisplayName("A response's codes are traced to their sites: agreed where the body fires the site, else a reader's"
            + " defect, and a code no site holds")
    void tracesEachCodeTheResponseNames() throws AnalyzerException {
        final List<PathTo> paths = Analysed.pathsTo(Parsed.class, "create", "(Ljava/lang/String;)V");
        final Map<String, Object> sent = new LinkedHashMap<>();
        sent.put("period", 7L);
        sent.put("name", "a");
        final Map<String, String> traced = FailureTrace.of(paths, new Verdicts(sent, ChainRows.NONE,
                        new InProcessMethodRuns(FailureTraceTest.class.getClassLoader())),
                "{\"errors\":[{\"code\":\"period.seven\"},{\"code\":\"name.blank\"},{\"code\":\"other.code\"}],"
                        + "\"message\":\"Validation errors exist.\"}");
        assertAll(
                () -> assertThat(traced).containsEntry("period.seven", "agreed"),
                () -> assertThat(traced).containsEntry("name.blank", "reader defect"),
                () -> assertThat(traced).containsEntry("other.code", "no site"),
                () -> assertThat(traced).doesNotContainKey("Validation errors exist."));
    }

    @Test
    @DisplayName("A part of a site's code the analysis couldn't read matches any text")
    void matchesAnUnreadPartOfACode() {
        assertAll(
                () -> assertThat(FailureTrace.matches("validation.msg.*.clientId*.cannot.be.blank",
                        "validation.msg.loan.clientId.cannot.be.blank")).isTrue(),
                () -> assertThat(FailureTrace.matches("validation.msg.*.cannot.be.blank",
                        "validation.msg.loan.clientId.not.found")).isFalse(),
                () -> assertThat(FailureTrace.matches("*", "anything")).isFalse());
    }
}
