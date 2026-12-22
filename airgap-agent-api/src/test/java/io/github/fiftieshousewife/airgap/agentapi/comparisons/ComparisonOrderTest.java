package io.github.fiftieshousewife.airgap.agentapi.comparisons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ComparisonOrderTest {

    private static final int GETFIELD = 180;
    private static final int ICONST_0 = 3;
    private static final int IFEQ = 153;
    private static final int GOTO = 167;
    private static final int AALOAD = 50;
    private static final int CHECKCAST = 192;

    @Test
    @DisplayName("Numbers each jump on a value, comparing call and array item read, and not a jump on a call's result")
    void numbersComparisonsInOrder() {
        final ComparisonOrder order = new ComparisonOrder();
        order.field(GETFIELD, "active", "Z");
        final int onField = order.jump(IFEQ);
        final int equalsCall = order.call("equals", "(Ljava/lang/Object;)Z");
        final int onCall = order.jump(IFEQ);
        final int itemRead = order.instruction(AALOAD);
        final int onGoto = order.jump(GOTO);
        final int objectsEquals = order.staticCall("java/util/Objects", "equals",
                "(Ljava/lang/Object;Ljava/lang/Object;)Z");
        assertThat(new int[] {onField, equalsCall, onCall, itemRead, onGoto, objectsEquals})
                .containsExactly(0, 1, ComparisonOrder.NOT_COMPARED, 2, ComparisonOrder.NOT_COMPARED, 3);
    }

    @Test
    @DisplayName("Keeps the name read past a constant, and whether it was a boolean or a comparing call's result")
    void keepsWhatWasRead() {
        final ComparisonOrder order = new ComparisonOrder();
        order.field(GETFIELD, "active", "Z");
        final boolean afterBoolean = order.lastIsBoolean();
        order.field(GETFIELD, "code", "Ljava/lang/String;");
        order.instruction(ICONST_0);
        final String readPastConstant = order.lastRead();
        order.call("equals", "(Ljava/lang/Object;)Z");
        assertAll(
                () -> assertThat(afterBoolean).isTrue(),
                () -> assertThat(readPastConstant).isEqualTo("code"),
                () -> assertThat(order.lastIsCompared()).isTrue());
    }

    @Test
    @DisplayName("A cast leaves what was read, two other instructions clear it")
    void castKeepsTheRead() {
        final ComparisonOrder order = new ComparisonOrder();
        order.call("getStatus", "()Ljava/lang/Object;");
        order.type(CHECKCAST);
        final String afterCast = order.lastRead();
        order.other();
        order.other();
        assertAll(
                () -> assertThat(afterCast).isEqualTo("getStatus"),
                () -> assertThat(order.lastRead()).isNull());
    }
}
