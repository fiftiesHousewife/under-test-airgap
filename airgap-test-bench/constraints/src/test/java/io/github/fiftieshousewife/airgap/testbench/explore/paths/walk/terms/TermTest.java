package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TermTest {

    @Test
    @DisplayName("A term is cut down once, and the same cut-down term is given each time after")
    void cutsATermDownOnce() {
        final Term large = new Operation("+", new Param(1), new Param(2));
        final AtomicInteger cuts = new AtomicInteger();
        final Term first = large.cutDown(ignoredTerm -> {
            cuts.incrementAndGet();
            return new Unknown("big");
        });
        assertAll(
                () -> assertThat(large.cutDown(ignoredTerm -> new Param(3))).isSameAs(first),
                () -> assertThat(cuts).hasValue(1));
    }
}
