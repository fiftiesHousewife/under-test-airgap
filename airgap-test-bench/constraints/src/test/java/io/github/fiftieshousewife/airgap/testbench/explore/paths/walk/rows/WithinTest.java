package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class WithinTest {

    @Test
    @DisplayName("A term holding the same part twice at every level is walked once for each part, not for each way")
    void walksASharedPartOnce() {
        Term top = new Const(0);
        for (int level = 0; level < 20; level++) {
            top = new Merge(Arrays.asList(top, top));
        }
        assertThat(Terms.within(top).count()).isEqualTo(21);
    }

    @Test
    @DisplayName("A chain of parts no other part shares is followed to a depth of 30 and no further")
    void stopsAtTheDeepestLevel() {
        final Term bottom = new Const(1);
        Term top = bottom;
        for (int level = 0; level < 100; level++) {
            top = new Operation("+", top, new Const(level));
        }
        assertThat(Terms.within(top)).doesNotContain(bottom);
    }
}
