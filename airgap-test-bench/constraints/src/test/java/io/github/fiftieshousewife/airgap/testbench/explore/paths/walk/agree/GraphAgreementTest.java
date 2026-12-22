package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.agree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Handler;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Loans;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Lambdas;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.graph.Applying;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.graph.Recorded;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Translating;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.HandlerGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.MethodGraph;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.objectweb.asm.Type;

class GraphAgreementTest {

    static Stream<Arguments> handlers() {
        return Stream.of(
                Arguments.of(Applying.class, "create"),
                Arguments.of(Handler.class, "create"),
                Arguments.of(Handler.class, "limited"),
                Arguments.of(Recorded.class, "create"),
                Arguments.of(Recorded.class, "each"),
                Arguments.of(Loans.class, "create"),
                Arguments.of(Lambdas.class, "each"),
                Arguments.of(Lambdas.class, "passed"),
                Arguments.of(Lambdas.class, "referred"));
    }

    @ParameterizedTest(name = "{0}.{1}")
    @MethodSource("handlers")
    void eachPathPathReadingFindsIsARouteThroughTheGraph(final Class<?> type, final String name) {
        final MethodRef handler = handler(type, name);
        final Walker w = WalkFixtures.walker();
        final List<PathTo> paths = w.paths(handler.getOwner(), handler.getName(), handler.getDesc());
        final GraphAgreement agreement = new GraphAgreement(HandlerGraph.of(handler, m -> graphOf(w, m)),
                new Translating(w, handler), w.outcomes()::catches);
        final List<ExpectedPath> expected = ExpectedPath.inGraph(paths);
        assertAll(
                () -> assertThat(expected).isNotEmpty(),
                () -> assertThat(agreement.of(expected)).isEmpty());
    }

    @Test
    @DisplayName("A path whose site is in a method the graph left out disagrees with the graph")
    void findsAPathTheGraphHasNoRouteFor() {
        final MethodRef handler = handler(Lambdas.class, "passed");
        final Walker w = WalkFixtures.walker();
        final List<PathTo> paths = w.paths(handler.getOwner(), handler.getName(), handler.getDesc());
        final HandlerGraph withoutLambdas = HandlerGraph.of(handler, m -> m.getName().startsWith("lambda$") ? null
                : graphOf(w, m));
        assertThat(new GraphAgreement(withoutLambdas, new Translating(w, handler), w.outcomes()::catches)
                .of(ExpectedPath.inGraph(paths))).isNotEmpty();
    }

    static MethodRef handler(final Class<?> type, final String name) {
        final Method m = Arrays.stream(type.getDeclaredMethods())
                .filter(x -> x.getName().equals(name))
                .findFirst()
                .orElseThrow(IllegalArgumentException::new);
        return new MethodRef(Type.getInternalName(type), name, Type.getMethodDescriptor(m));
    }

    private static MethodGraph graphOf(final Walker w, final MethodRef m) {
        final MethodSummary s = w.readSummary(m);
        return s == null ? null : s.getGraph();
    }
}
