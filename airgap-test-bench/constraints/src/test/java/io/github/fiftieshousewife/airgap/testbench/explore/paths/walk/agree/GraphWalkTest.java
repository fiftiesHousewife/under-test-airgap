package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.agree;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.HandlerGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.MethodGraph;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class GraphWalkTest {

    @ParameterizedTest(name = "{0}.{1}")
    @MethodSource("io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.agree.GraphAgreementTest#handlers")
    void readsTheSameGraphAsPathReadingWithNoPaths(final Class<?> type, final String name) {
        final MethodRef handler = GraphAgreementTest.handler(type, name);
        final Walker paths = WalkFixtures.walker();
        paths.paths(handler.getOwner(), handler.getName(), handler.getDesc());
        final HandlerGraph read = WalkFixtures.walker().graph(handler);
        assertThat(read.methods())
                .isNotEmpty()
                .allSatisfy(m -> assertThat(read.graph(m).getNodes()).isEqualTo(graphOf(paths, m).getNodes()));
    }

    private static MethodGraph graphOf(final Walker w, final MethodRef m) {
        final MethodSummary s = w.readSummary(m);
        return s == null ? null : s.getGraph();
    }
}
