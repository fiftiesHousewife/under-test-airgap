package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class KeptSubstitutionsTest {

    private static final Term SHARED = new Const("shared");
    private static final Term DONE = new Const("done");
    private static final UnaryOperator<Term> TO_DONE = ignored -> DONE;

    @Test
    @DisplayName("A term met again with the same arguments is substituted once, and again once the arguments change")
    void substitutesATermOnceForTheSameArguments() {
        final KeptSubstitutions kept = new KeptSubstitutions();
        final AtomicInteger made = new AtomicInteger();
        final UnaryOperator<Term> substitute = ignored -> {
            made.incrementAndGet();
            return DONE;
        };
        final Map<Integer, Term> first = new HashMap<>();
        final Map<Integer, Term> second = new HashMap<>();
        kept.of(SHARED, first, substitute);
        final Term again = kept.of(SHARED, first, substitute);
        final int sameArguments = made.get();
        kept.of(SHARED, second, substitute);
        assertAll(
                () -> assertThat(again).isSameAs(DONE),
                () -> assertThat(sameArguments).isEqualTo(1),
                () -> assertThat(made.get()).isEqualTo(2));
    }

    @Test
    @DisplayName("A term whose substitution used other arguments on the way is not kept for the first ones")
    void keepsNothingWhenOtherArgumentsCameBetween() {
        final KeptSubstitutions kept = new KeptSubstitutions();
        final AtomicInteger made = new AtomicInteger();
        final Map<Integer, Term> outer = new HashMap<>();
        final Map<Integer, Term> inner = new HashMap<>();
        final UnaryOperator<Term> substitute = ignored -> {
            made.incrementAndGet();
            return kept.of(new Const("inside"), inner, TO_DONE);
        };
        kept.of(SHARED, outer, substitute);
        kept.of(SHARED, outer, substitute);
        assertThat(made.get()).isEqualTo(2);
    }
}
