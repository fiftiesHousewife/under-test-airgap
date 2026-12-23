package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ItemsTest {

    private static final Each KEYS = Each.key(new Param(1));
    private static final Object UNDECIDED = new Object();

    @Test
    @DisplayName("A key loop the run left is judged at the place of the key it held last, among the keys sent now")
    void findsALeftKeyLoopsLastPassByItsKey() {
        final Rounds left = Rounds.NONE.ended(Round.builder()
                .item(KEYS)
                .pass(1)
                .outer(Collections.emptyMap())
                .held("b")
                .build());
        assertAll(
                () -> assertThat(lastPass(left, Arrays.asList("b", "c"))).isEqualTo(OptionalInt.of(0)),
                () -> assertThat(lastPass(left, Arrays.asList("a", "c"))).isEqualTo(OptionalInt.empty()),
                () -> assertThat(lastPass(Rounds.NONE.ended(Round.builder()
                        .item(KEYS)
                        .pass(1)
                        .outer(Collections.emptyMap())
                        .build()), Arrays.asList("a", "c"))).isEqualTo(OptionalInt.of(1)));
    }

    private static Object lastPass(final Rounds rounds, final List<String> keys) {
        final Items items = new Items(ignoredLoop -> keys, UNDECIDED, (ignoredMerge, ignoredWays) -> LastPasses.NONE);
        return items.within(rounds, () -> items.lastPass(KEYS));
    }
}
