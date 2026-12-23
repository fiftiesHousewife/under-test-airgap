package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Sessions.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Sessions.path;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Judging.State;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JudgingTest {

    private static final PathTo A_IS_ONE = path(new Condition("==", field("a"), new Const(1L)));

    @Test
    @DisplayName("A path is taken when each of its conditions holds on the body, and not when one fails")
    void judgesAPathOnTheBody() {
        assertAll(
                () -> assertThat(Sessions.on("{\"a\":1}").judging.state(A_IS_ONE)).isEqualTo(State.FIRES),
                () -> assertThat(Sessions.on("{\"a\":2}").judging.state(A_IS_ONE)).isEqualTo(State.CLEAR));
    }

    @Test
    @DisplayName("A path whose condition can't be decided is perhaps taken")
    void leavesAnUndecidedPathMaybe() {
        final PathTo p = path(new Condition("<", field("name"), new Const("z")));
        assertThat(Sessions.on("{\"name\":\"a\"}").judging.state(p)).isEqualTo(State.MAYBE);
    }

    @Test
    @DisplayName("A path that reads nothing of the body is clear, and kept as failing whatever the body when it holds")
    void keepsAPathTakenWhateverTheBody() {
        final Solve s = Sessions.on("{}");
        final PathTo p = path(new Condition("==", new Const(1L), new Const(1L)));
        assertAll(
                () -> assertThat(s.judging.state(p)).isEqualTo(State.CLEAR),
                () -> assertThat(s.judging.anyBody).containsExactly("Handler.create:1 " + new Const("error.invalid")));
    }

    @Test
    @DisplayName("A path judged again on the same values is remembered, not judged afresh")
    void remembersAVerdict() {
        final Solve s = Sessions.on("{\"a\":1}");
        s.judging.state(A_IS_ONE);
        s.judging.state(A_IS_ONE);
        assertAll(
                () -> assertThat(s.judging.judged).isEqualTo(1),
                () -> assertThat(s.judging.remembered).isEqualTo(1));
    }

    @Test
    @DisplayName("Past the time limit a path is perhaps taken")
    void stopsAtTheTimeLimit() {
        final Solve s = Sessions.on("{\"a\":1}");
        s.deadline = System.nanoTime() - 1;
        assertThat(s.judging.state(A_IS_ONE)).isEqualTo(State.MAYBE);
    }
}
