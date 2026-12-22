package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Sessions.field;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Thrown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MergesTest {

    @Test
    @DisplayName("Values merged without their conditions are the one value they agree on")
    void takesTheValueMergedValuesAgreeOn() {
        final Solve s = Sessions.on("{\"a\":5,\"b\":2,\"c\":5.0}");
        assertAll(
                () -> assertThat(s.evaluating.eval(merge(new Const(0L), field("a")))).isEqualTo(5L),
                () -> assertThat(s.evaluating.eval(merge(field("a"), field("b")))).isSameAs(Solve.UNKNOWN),
                () -> assertThat(s.evaluating.eval(merge(field("a"), field("c")))).isEqualTo(5L));
    }

    @Test
    @DisplayName("Merged constants are the last that is not null, and an absent field is null")
    void fallsBackToConstantsAndNull() {
        final Solve s = Sessions.on("{}");
        assertAll(
                () -> assertThat(s.evaluating.eval(merge(new Const(null), new Const(7L)))).isEqualTo(7L),
                () -> assertThat(s.evaluating.eval(merge(new Const(7L), field("missing")))).isEqualTo(7L),
                () -> assertThat(s.evaluating.eval(merge(field("missing")))).isNull());
    }

    @Test
    @DisplayName("A branch whose value throws never reaches where branches join, so the merge is another's value")
    void leavesOutABranchThatThrows() {
        final Solve s = Sessions.on("{\"a\":\"x\"}");
        final Term parsed = CallTo.builder()
                .owner("java/lang/Integer")
                .name("parseInt")
                .descriptor("(Ljava/lang/String;)I")
                .receiver(null)
                .arguments(Collections.singletonList(field("a")))
                .build();
        assertAll(
                () -> assertThat(s.evaluating.eval(merge(parsed, new Const(null)))).isNull(),
                () -> assertThat(s.evaluating.eval(merge(parsed, new Const(7L)))).isEqualTo(7L),
                () -> assertThat(s.evaluating.eval(merge(parsed))).isInstanceOf(Thrown.class));
    }

    @Test
    @DisplayName("A value carried round a loop is undecided, though its value before the loop is known")
    void keepsAValueCarriedRoundALoopUndecided() {
        final Solve s = Sessions.on("{\"a\":5}");
        final Term carried = merge(field("a"), new Unknown("loop"));
        final Term added = CallTo.builder()
                .owner("java/lang/Long")
                .name("sum")
                .descriptor("(JJ)J")
                .receiver(null)
                .arguments(Arrays.asList(carried, field("a")))
                .build();
        assertAll(
                () -> assertThat(s.evaluating.eval(carried)).isSameAs(Solve.UNKNOWN),
                () -> assertThat(s.evaluating.eval(merge(field("a"), added))).isSameAs(Solve.UNKNOWN),
                () -> assertThat(s.evaluating.eval(merge(field("a"), new Unknown("other")))).isEqualTo(5L));
    }

    @Test
    @DisplayName("Values merged with their conditions are the last whose conditions hold")
    void takesTheValueWhoseConditionsHold() {
        final Term size = new Merge(Arrays.asList(new Const("small"), new Const("big")), Arrays.asList(
                only(new Condition("<", field("a"), new Const(10L))),
                only(new Condition(">=", field("a"), new Const(10L)))));
        assertAll(
                () -> assertThat(Sessions.on("{\"a\":20}").evaluating.eval(size)).isEqualTo("big"),
                () -> assertThat(Sessions.on("{\"a\":5}").evaluating.eval(size)).isEqualTo("small"),
                () -> assertThat(Sessions.on("{\"a\":\"x\"}").evaluating.eval(size)).isSameAs(Solve.UNKNOWN));
    }

    @Test
    @DisplayName("A branch whose conditions hold gives the value where a later one is ruled out, not where it may hold")
    void takesTheBranchThatHoldsOnlyWhereNoLaterOneMay() {
        final Condition five = new Condition("==", field("a"), new Const(5L));
        final Condition low = new Condition("<", field("name"), new Const("z"));
        final Term after = new Merge(Arrays.asList(field("a"), new Const(null)), Arrays.asList(only(five), only(low)));
        final Term otherwise = new Merge(Arrays.asList(field("a"), new Const(null)), Arrays.asList(only(five),
                Collections.singletonList(Arrays.asList(new Condition("!=", field("a"), new Const(5L)), low))));
        assertAll(
                () -> assertThat(Sessions.on("{\"a\":5,\"name\":\"x\"}").evaluating.eval(after))
                        .isSameAs(Solve.UNKNOWN),
                () -> assertThat(Sessions.on("{\"a\":5,\"name\":\"x\"}").evaluating.eval(otherwise))
                        .isEqualTo(5L));
    }

    @Test
    @DisplayName("A value set before the branches is undecided while a later branch that may replace it is undecided")
    void keepsAValueSetBeforeTheBranchesUndecidedWhileALaterOneMayReplaceIt() {
        final Term locale = new Merge(Arrays.asList(new Const(null), field("locale")), Arrays.asList(
                Collections.singletonList(Collections.emptyList()),
                Collections.singletonList(Arrays.asList(
                        new Condition("<", field("name"), new Const("z")),
                        new Condition("!=", field("locale"), new Const(null))))));
        assertAll(
                () -> assertThat(Sessions.on("{\"locale\":\"en\",\"name\":\"x\"}").evaluating.eval(locale))
                        .isSameAs(Solve.UNKNOWN),
                () -> assertThat(Sessions.on("{\"name\":\"x\"}").evaluating.eval(locale)).isNull());
    }

    @Test
    @DisplayName("A value set under conditions is undecided while a branch reached under the same ones is undecided")
    void keepsAValueUndecidedWhileABranchOnItsWayIsUndecided() {
        final Condition present = new Condition("!=", field("a"), new Const(null));
        final Term flag = new Merge(Arrays.asList(new Const(1L), new Const(0L)), Arrays.asList(
                only(present),
                Collections.singletonList(Arrays.asList(present,
                        new Condition("<", field("name"), new Const("z"))))));
        assertThat(Sessions.on("{\"a\":5,\"name\":\"x\"}").evaluating.eval(flag)).isSameAs(Solve.UNKNOWN);
    }

    @Test
    @DisplayName("Alternatives hold if one holds in full, are undecided if one might, and fail otherwise")
    void judgesAlternatives() {
        final Solve s = Sessions.on("{\"a\":0,\"b\":2,\"name\":\"x\"}");
        final List<Condition> aIsOne = Collections.singletonList(new Condition("==", field("a"), new Const(1L)));
        final List<Condition> bIsTwo = Collections.singletonList(new Condition("==", field("b"), new Const(2L)));
        final List<Condition> undecided = Collections.singletonList(
                new Condition("<", field("name"), new Const("z")));
        assertAll(
                () -> assertThat(s.merges.holds(Arrays.asList(aIsOne, bIsTwo))).isEqualTo(Boolean.TRUE),
                () -> assertThat(s.merges.holds(Collections.singletonList(aIsOne))).isEqualTo(Boolean.FALSE),
                () -> assertThat(s.merges.holds(Arrays.asList(aIsOne, undecided))).isSameAs(Solve.UNKNOWN));
    }

    private static Term merge(final Term... values) {
        return new Merge(Arrays.asList(values));
    }

    private static List<List<Condition>> only(final Condition c) {
        return Collections.singletonList(Collections.singletonList(c));
    }
}
