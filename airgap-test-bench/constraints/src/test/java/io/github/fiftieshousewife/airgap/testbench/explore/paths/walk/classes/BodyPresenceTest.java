package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BodyPresenceTest {

    private static final BodyRead RATE = new BodyRead(new Const("rate"), new Param(1), "get");
    private static final BodyRead HAS_RATE = new BodyRead(new Const("rate"), new Param(1), "has");

    @Test
    @DisplayName("A member read with get, or either null or a member, may be absent; a check that it is there is not")
    void tellsWhatMayBeAbsent() {
        assertAll(
                () -> assertThat(BodyPresence.mayBeAbsent(RATE)).isTrue(),
                () -> assertThat(BodyPresence.mayBeAbsent(new Merge(Arrays.asList(new Const(null), RATE)))).isTrue(),
                () -> assertThat(BodyPresence.mayBeAbsent(HAS_RATE)).isFalse(),
                () -> assertThat(BodyPresence.mayBeAbsent(new Const(1))).isFalse());
    }

    @Test
    @DisplayName("A comparison of a member with zero or null says it is present where unequal and absent where equal")
    void readsTheMemberAConditionChecks() {
        assertAll(
                () -> assertThat(BodyPresence.presentBy(new Condition("!=", HAS_RATE, new Const(0)))).isEqualTo("rate"),
                () -> assertThat(BodyPresence.absentBy(new Condition("==", RATE, new Const(null)))).isEqualTo("rate"),
                () -> assertThat(BodyPresence.presentBy(new Condition("==", RATE, new Const(null)))).isNull(),
                () -> assertThat(BodyPresence.presentBy(new Condition("!=", RATE, new Const(5)))).isNull());
    }
}
