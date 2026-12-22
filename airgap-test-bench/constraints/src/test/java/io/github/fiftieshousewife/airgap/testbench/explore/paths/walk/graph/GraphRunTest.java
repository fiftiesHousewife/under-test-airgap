package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.graph.Applying;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Translating;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class GraphRunTest {

    private static final MethodRef CREATE = new MethodRef(Type.getInternalName(Applying.class), "create",
            "(Ljava/lang/String;)V");
    private static final Function<Condition, Object> UNDECIDED = c -> c;

    @Test
    @DisplayName("A gate in a lambda passed down two calls reads in the handler's terms")
    void readsALambdaPassedDownInTheHandlersTerms() {
        final Route r = firstReaching("term.negative", UNDECIDED).orElseThrow(AssertionError::new);
        final String last = r.getGates().get(r.getGates().size() - 1).getInHandler().toString();
        assertAll(
                () -> assertThat(r.getMethod().getName()).startsWith("lambda$"),
                () -> assertThat(last).contains("body[term]").doesNotContain("p0"));
    }

    @Test
    @DisplayName("An optional's orElseThrow runs its lambda only past a gate on whether the optional is empty")
    void throwsWhatOrElseThrowsLambdaMakesWhenTheOptionalIsEmpty() {
        final Route r = firstReaching("product.not.found", UNDECIDED).orElseThrow(AssertionError::new);
        assertThat(r.getGates()).anyMatch(g -> g.getInHandler().toString().contains("isEmpty"));
    }

    @Test
    @DisplayName("A gate the body decides takes only the side that holds")
    void takesOnlyTheSideTheBodyDecides() {
        final Function<Condition, Object> notEmpty = c -> c.toString().contains("isEmpty")
                ? Boolean.valueOf(c.toString().contains("== 0"))
                : c;
        assertThat(firstReaching("product.not.found", notEmpty)).isEmpty();
    }

    private static Optional<Route> firstReaching(final String code, final Function<Condition, Object> holds) {
        final Walker w = WalkFixtures.walker();
        w.paths(CREATE.getOwner(), CREATE.getName(), CREATE.getDesc());
        final HandlerGraph g = HandlerGraph.of(CREATE, m -> graphOf(w, m));
        return GraphRun.builder()
                .graph(g)
                .exits(Exits.of(g))
                .inCaller(new Translating(w))
                .holds(holds)
                .build()
                .first(r -> String.valueOf(r.getEnd().getValue()).contains(code));
    }

    private static MethodGraph graphOf(final Walker w, final MethodRef m) {
        final MethodSummary s = w.readSummary(m);
        return s == null ? null : s.getGraph();
    }
}
