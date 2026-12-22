package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.agree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.GraphText;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.HandlerGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.MethodGraph;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class GraphWalkTest {

    @ParameterizedTest(name = "{0}.{1}")
    @MethodSource("io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.agree.GraphAgreementTest#handlers")
    void readsTheSameGraphAsPathReadingWithNoPaths(final Class<?> type, final String name) {
        final MethodRef handler = GraphAgreementTest.handler(type, name);
        final Walker paths = WalkFixtures.walker();
        paths.paths(handler.getOwner(), handler.getName(), handler.getDesc());
        final Map<String, Set<String>> expected = GraphText.of(HandlerGraph.of(handler, m -> graphOf(paths, m)));
        final Map<String, Set<String>> read = GraphText.of(WalkFixtures.walker().graph(handler));
        assertAll(
                () -> assertThat(expected).isNotEmpty(),
                () -> assertThat(GraphText.differences(expected, read)).isEmpty());
    }

    private static MethodGraph graphOf(final Walker w, final MethodRef m) {
        final MethodSummary s = w.readSummary(m);
        return s == null ? null : s.getGraph();
    }
}
