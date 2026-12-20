package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.calls.Analysed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.ChainRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Ordered;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.MethodRuns;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class TallyTest {

    private static final Judge JUDGE = new Judge(ChainRows.NONE, MethodRuns.NONE);

    @Test
    @DisplayName("An edit breaks an earlier path only if it was clear before, not if it fired already")
    void breaksAnEarlierPathOnlyWhenItWasClear() throws AnalyzerException {
        final List<PathTo> paths = Analysed.pathsTo(Ordered.class, "create", "(Ljava/lang/String;)V");
        final int later = indexOf(paths, "b.zero");
        final Tally broken = Tally.of(paths, body(1, 1), JUDGE);
        assertAll(
                () -> assertThat(broken.firesBefore(later, Tally.of(paths, body(0, 0), JUDGE))).isTrue(),
                () -> assertThat(broken.firesBefore(later, Tally.of(paths, body(1, 0), JUDGE))).isFalse());
    }

    private static int indexOf(final List<PathTo> paths, final String code) {
        for (int each = 0; each < paths.size(); each++) {
            if (code.equals(paths.get(each).getSite().code())) {
                return each;
            }
        }
        throw new IllegalArgumentException(code);
    }

    private static Map<String, Object> body(final int a, final int b) {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("a", a);
        body.put("b", b);
        body.put("c", 1);
        return body;
    }
}
