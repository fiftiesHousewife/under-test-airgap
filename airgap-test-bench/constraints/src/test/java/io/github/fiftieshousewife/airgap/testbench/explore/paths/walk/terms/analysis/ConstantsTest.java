package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.TermFixtures.call;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.TermFixtures.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ConstantsTest {

    @Test
    @DisplayName("A comparison of two constants holds or not, numbers compared by value")
    void judgesComparisonsOfConstants() {
        assertAll(
                () -> assertThat(Constants.constant(new Condition("==", new Const(1L), new Const(1.0)))).isTrue(),
                () -> assertThat(Constants.constant(new Condition("!=", new Const("a"), new Const("a")))).isFalse(),
                () -> assertThat(Constants.constant(new Condition("<", new Const(1L), new Const(2)))).isTrue(),
                () -> assertThat(Constants.constant(new Condition(">=", new Const(1L), new Const(2)))).isFalse(),
                () -> assertThat(Constants.constant(new Condition("<=", new Const(2L), new Const(2)))).isTrue(),
                () -> assertThat(Constants.constant(new Condition(">", new Const(2L), new Const(2)))).isFalse(),
                () -> assertThat(Constants.constant(new Condition("<", new Const("a"), new Const("b")))).isNull(),
                () -> assertThat(Constants.constant(new Condition("==", field("a"), new Const(1L)))).isNull(),
                () -> assertThat(Constants.constant(new Condition("==", new Const("float-const"), new Const(1L))))
                        .isNull());
    }

    @Test
    @DisplayName("An object being made is a constant of its own, and its constructor's call shows what made it")
    void findsObjectsBeingMade() {
        final Made made = new Made("a/B", 3);
        final CallTo init = call(made).toBuilder().name("<init>").build();
        assertAll(
                () -> assertThat(Constants.madeBy(made)).isSameAs(made),
                () -> assertThat(Constants.madeBy(init)).isSameAs(made),
                () -> assertThat(Constants.madeBy(call(made))).isNull(),
                () -> assertThat(Constants.constantValue(init)).isSameAs(Constants.SOME_OBJECT),
                () -> assertThat(Constants.constantValue(new Const(4L))).isEqualTo(4L),
                () -> assertThat(Constants.constantValue(field("a"))).isSameAs(Constants.NOT_CONSTANT),
                () -> assertThat(Constants.constant(new Condition("!=", init, new Const(null)))).isTrue());
    }
}
