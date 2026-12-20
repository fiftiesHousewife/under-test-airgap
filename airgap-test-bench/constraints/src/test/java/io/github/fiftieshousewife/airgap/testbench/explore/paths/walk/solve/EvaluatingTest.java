package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Thrown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.ClassLiteral;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.EachKey;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FirstItem;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Joined;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Operation;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Sessions.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Sessions.has;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

class EvaluatingTest {

    @Test
    @DisplayName("A class named in code is the class itself, so an enum's lookup by its class finds the constant")
    void evaluatesAClassLiteralAsTheClass() {
        final Term lookup = CallTo.builder()
                .owner("java/lang/Enum")
                .name("valueOf")
                .descriptor("(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;")
                .receiver(null)
                .arguments(Arrays.asList(new Const(new ClassLiteral("java.time.DayOfWeek")), field("day")))
                .build();
        assertThat(Sessions.on("{\"day\":\"MONDAY\"}").evaluating.eval(lookup)).isEqualTo(DayOfWeek.MONDAY);
    }

    @Test
    @DisplayName("A read of the body is the value its field holds, or whether it holds the field")
    void readsTheBody() {
        final Solve s = Sessions.on("{\"amount\":5,\"name\":\"x\"}");
        assertAll(
                () -> assertThat(s.evaluating.eval(field("amount"))).isEqualTo(5L),
                () -> assertThat(s.evaluating.eval(field("missing"))).isNull(),
                () -> assertThat(s.evaluating.eval(has("name"))).isEqualTo(true),
                () -> assertThat(s.evaluating.eval(has("missing"))).isEqualTo(false));
    }

    @Test
    @DisplayName("A read of a field named only at run time, or of each key outside a key's turn, is undecided")
    void leavesUnnamedReadsUndecided() {
        final Solve s = Sessions.on("{\"amount\":5}");
        assertAll(
                () -> assertThat(s.evaluating.eval(new BodyRead(new Param(3), null, "get"))).isSameAs(Solve.UNKNOWN),
                () -> assertThat(s.evaluating.eval(new EachKey(null))).isSameAs(Solve.UNKNOWN));
    }

    @Test
    @DisplayName("A list's first item is its first element, null for an empty list, and undecided for anything else")
    void takesTheFirstItem() {
        final Solve s = Sessions.on("{\"lines\":[4,5],\"none\":[],\"name\":\"x\"}");
        assertAll(
                () -> assertThat(s.evaluating.eval(new FirstItem(field("lines")))).isEqualTo(4L),
                () -> assertThat(s.evaluating.eval(new FirstItem(field("none")))).isNull(),
                () -> assertThat(s.evaluating.eval(new FirstItem(field("name")))).isSameAs(Solve.UNKNOWN));
    }

    @Test
    @DisplayName("Joined text puts each part's value in its place, and is undecided if any part is")
    void joinsText() {
        final Solve s = Sessions.on("{\"id\":7}");
        assertAll(
                () -> assertThat(s.evaluating.eval(
                        new Joined("client-\u0001.x", Collections.singletonList(field("id")))))
                        .isEqualTo("client-7.x"),
                () -> assertThat(s.evaluating.eval(new Joined("client-\u0001", Collections.singletonList(
                        new BodyRead(new Param(3), null, "get"))))).isSameAs(Solve.UNKNOWN));
    }

    @Test
    @DisplayName("Lengths, indexes and arithmetic work on the values the body holds")
    void runsOperations() {
        final Solve s = Sessions.on("{\"name\":\"abc\",\"lines\":[1],\"a\":3}");
        assertAll(
                () -> assertThat(s.evaluating.eval(new Operation("length", field("name"), null))).isEqualTo(3),
                () -> assertThat(s.evaluating.eval(new Operation("length", field("lines"), null))).isEqualTo(1),
                () -> assertThat(s.evaluating.eval(new Operation("[]", field("lines"), new Const(5L))))
                        .isInstanceOf(Thrown.class),
                () -> assertThat(s.evaluating.eval(new Operation("iadd", field("a"), new Const(2L)))).isEqualTo(5L),
                () -> assertThat(s.evaluating.eval(new Operation("lsub", field("a"), new Const(2L)))).isEqualTo(1L),
                () -> assertThat(s.evaluating.eval(new Operation("imul", field("a"), new Const(2L)))).isEqualTo(6L),
                () -> assertThat(s.evaluating.eval(new Operation("cmp", field("a"), new Const(2L)))).isEqualTo(1),
                () -> assertThat(s.evaluating.eval(new Operation("instanceof X", field("a"), null)))
                        .isSameAs(Solve.UNKNOWN));
    }

    @Test
    @DisplayName("A condition on a value's shape holds when the body's value is not of that shape, and not when absent")
    void judgesShapes() {
        final Solve s = Sessions.on("{\"address\":{},\"lines\":\"x\",\"amount\":\"12.5\"}");
        assertAll(
                () -> assertThat(s.evaluating.eval(new Condition("not object", field("address"), null)))
                        .isEqualTo(false),
                () -> assertThat(s.evaluating.eval(new Condition("not array", field("lines"), null))).isEqualTo(true),
                () -> assertThat(s.evaluating.eval(new Condition("not number", field("amount"), null)))
                        .isEqualTo(false),
                () -> assertThat(s.evaluating.eval(new Condition("not object", field("missing"), null)))
                        .isEqualTo(false),
                () -> assertThat(s.evaluating.eval(new Condition("switch", field("amount"), null)))
                        .isSameAs(Solve.UNKNOWN));
    }

    @Test
    @DisplayName("A condition on constants alone is decided without the body")
    void judgesConstants() {
        final Solve s = Sessions.on("{}");
        assertAll(
                () -> assertThat(s.evaluating.eval(new Condition("==", new Const(1L), new Const(1L)))).isEqualTo(true),
                () -> assertThat(s.evaluating.eval(new Condition(">", new Const(1L), new Const(2L)))).isEqualTo(false));
    }
}
