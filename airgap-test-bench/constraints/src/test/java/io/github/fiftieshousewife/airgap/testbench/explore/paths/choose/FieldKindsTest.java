package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.calls.Analysed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.ChainRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Parsed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.MethodRuns;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class FieldKindsTest {

    @Test
    @DisplayName("A field whose text a call returning a number reads is sent only numbers, whatever the example holds;"
            + " another keeps the example's kind")
    void sendsEachFieldOnlyTheKindTheCodeReads() throws AnalyzerException {
        final List<PathTo> paths = Analysed.pathsTo(Parsed.class, "create", "(Ljava/lang/String;)V");
        final Map<String, Object> example = example();
        final FieldKinds kinds = FieldKinds.of(paths, example);
        final FieldPath period = new FieldPath(Collections.singletonList("period"));
        final FieldPath name = new FieldPath(Collections.singletonList("name"));
        assertAll(
                () -> assertThat(kinds.allows(period, true)).isFalse(),
                () -> assertThat(kinds.allows(period, "x")).isFalse(),
                () -> assertThat(kinds.allows(period, 3L)).isTrue(),
                () -> assertThat(kinds.allows(name, 1L)).isFalse(),
                () -> assertThat(kinds.allows(name, "b")).isTrue());
    }

    @Test
    @DisplayName("A choice lists where the example and the code disagree: a field of another kind, and one left out")
    void listsWhereTheExampleAndTheCodeDisagree() throws AnalyzerException {
        final List<PathTo> paths = Analysed.pathsTo(Parsed.class, "create", "(Ljava/lang/String;)V");
        final Map<String, Object> example = example();
        final Gaps gaps = new Chooser(paths, ChainRows.NONE, MethodRuns.NONE).choose(example).getGaps();
        assertThat(gaps.getConflicts()).contains("period: the example holds a string, the code reads a number");
    }

    private static Map<String, Object> example() {
        final Map<String, Object> example = new LinkedHashMap<>();
        example.put("period", "7");
        example.put("name", "a");
        return example;
    }
}
