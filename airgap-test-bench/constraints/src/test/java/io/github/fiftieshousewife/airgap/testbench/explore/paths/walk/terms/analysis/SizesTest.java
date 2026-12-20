package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.TermFixtures.call;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.TermFixtures.chain;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.TermFixtures.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SizesTest {

    @Test
    @DisplayName("A term's size counts its nodes, and stops soon after the most kept")
    void countsNodes() {
        assertAll(
                () -> assertThat(Sizes.size(new Const(1L), 0)).isEqualTo(1),
                () -> assertThat(Sizes.size(chain(3), 0)).isEqualTo(7),
                () -> assertThat(Sizes.size(call(field("a"), new Param(1)), 0)).isEqualTo(4),
                () -> assertThat(Sizes.size(chain(500), 0)).isLessThan(Sizes.MOST_NODES + 10));
    }

    @Test
    @DisplayName("A part a term repeats is counted once")
    void countsARepeatedPartOnce() {
        assertThat(Sizes.size(new Operation("+", chain(3), chain(3)), 0)).isEqualTo(9);
    }

    @Test
    @DisplayName("A gated value measured again among terms measured together is counted once")
    void countsARepeatedGateOnce() {
        final Term gate = new Merge(Arrays.asList(new Const(null), chain(5)),
                Arrays.asList(Collections.emptyList(),
                        Collections.singletonList(Collections.singletonList(new Condition("!=", chain(5), null)))));
        final Set<Term> counted = new HashSet<>();
        final int first = Sizes.sizeOnce(gate, 0, counted);
        assertAll(
                () -> assertThat(Sizes.sizeOnce(gate, 0, counted)).isEqualTo(1),
                () -> assertThat(Sizes.size(gate, 0)).isEqualTo(first));
    }

    @Test
    @DisplayName("A term too large is cut down to fit, each part too large becoming an unknown")
    void prunesLargeTerms() {
        final Term one = new Const(1L);
        final Term big = new Operation("+", chain(10), one);
        final Term pruned = Pruning.pruned(big, 9, 0);
        assertAll(
                () -> assertThat(Pruning.pruned(chain(3), 7, 0)).isEqualTo(chain(3)),
                () -> assertThat(Pruning.pruned(chain(3), 3, 0)).isInstanceOf(Unknown.class),
                () -> assertThat(Pruning.pruned(field("a"), 0, 0)).isEqualTo(field("a")),
                () -> assertThat(pruned).isInstanceOf(Operation.class),
                () -> assertThat(String.valueOf(((Operation) pruned).getLeft())).contains("?big"),
                () -> assertThat(((Operation) pruned).getRight()).isSameAs(one),
                () -> assertThat(Sizes.size(pruned, 0)).isLessThanOrEqualTo(9));
    }

    @Test
    @DisplayName("A list too large keeps its place as a list, with what it holds cut down")
    void prunesWhatAListHolds() {
        final Term pruned = Pruning.pruned(new Collected(new Made("java/util/ArrayList", 3), chain(10)), 9, 0);
        assertAll(
                () -> assertThat(pruned).isInstanceOf(Collected.class),
                () -> assertThat(Sizes.size(pruned, 0)).isLessThanOrEqualTo(9));
    }
}
