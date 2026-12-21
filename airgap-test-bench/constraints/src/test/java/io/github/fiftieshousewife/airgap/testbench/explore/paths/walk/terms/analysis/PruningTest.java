package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.TermFixtures.call;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.TermFixtures.field;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Limits;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PruningTest {

    private static final int ROOM = Limits.DEFAULTS.getTermSize();

    private static final CallTo CALL = call(new Param(0), new Param(1));

    @Test
    @DisplayName("An object made with many arguments, each cut down in the caller's terms, is read as the call")
    void keepsTheCallWhereTheCallerCutsDownWhatItReturns() {
        final Term made = call(null, IntStream.range(0, 60)
                .mapToObj(k -> call(field("x" + k), new Param(1)))
                .toArray(Term[]::new));
        assertThat(Pruning.liftedOrCall(made, Pruning.pruned(made, ROOM, 0), CALL)).isSameAs(CALL);
    }

    @Test
    @DisplayName("What a call returns is read in the caller's terms where they fit")
    void keepsWhatFits() {
        final Term made = call(field("x"), new Param(1));
        assertThat(Pruning.liftedOrCall(made, made, CALL)).isSameAs(made);
    }

    @Test
    @DisplayName("What a call returns, already cut down in the called method, is read as it is")
    void keepsWhatTheCalledMethodCutDown() {
        final Term made = call(new Unknown("big"), new Param(1));
        assertThat(Pruning.liftedOrCall(made, made, CALL)).isSameAs(made);
    }
}
