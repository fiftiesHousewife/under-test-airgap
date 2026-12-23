package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import java.util.Collections;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RefusalTypesTest {

    private static final Set<Integer> CAUGHT = Collections.singleton(2);

    @Test
    @DisplayName("A refused save may meet a check of its exception's type unless the check rules its type out")
    void mayHoldUnlessACheckOnTheCaughtExceptionRulesItsTypeOut() {
        assertAll(
                () -> assertThat(mayHold("==", "instanceof DataAccessException", 2)).isFalse(),
                () -> assertThat(mayHold("!=", "instanceof DataAccessException", 2)).isTrue(),
                () -> assertThat(mayHold("!=", "instanceof IOException", 2)).isFalse(),
                () -> assertThat(mayHold("==", "instanceof IOException", 2)).isTrue(),
                () -> assertThat(mayHold("<", "instanceof IOException", 2)).isTrue(),
                () -> assertThat(mayHold("==", "instanceof DataAccessException", 3)).isTrue(),
                () -> assertThat(RefusalTypes.mayHold(Collections.singletonList(new Condition("==",
                        new Operation("instanceof DataAccessException", new Param(2), null), new Const(1))), CAUGHT))
                        .isTrue(),
                () -> assertThat(RefusalTypes.mayHold(Collections.singletonList(new Condition("==",
                        new Operation("+", new Param(2), null), new Const(0))), CAUGHT)).isTrue());
    }

    private static boolean mayHold(final String operator, final String check, final int slot) {
        return RefusalTypes.mayHold(Collections.singletonList(new Condition(operator,
                new Operation(check, new Param(slot), null), new Const(0))), CAUGHT);
    }
}
