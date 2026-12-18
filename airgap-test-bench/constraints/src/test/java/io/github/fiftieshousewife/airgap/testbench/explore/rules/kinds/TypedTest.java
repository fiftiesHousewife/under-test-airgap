package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TypedTest {

    private static final Kind TYPED = RuleKind.TYPE.kind();

    @Test
    @DisplayName("Of two types the firmer source's is the stricter, and text only a number type refuses is x")
    void ordersTypesByFirmnessWithTextOnlyTheLooserTakes() {
        final TestHeld number = new TestHeld("term", List.of("integer"), 0);
        final TestHeld text = new TestHeld("term", List.of("string"), 1);
        final TestHeld untyped = new TestHeld("term", List.of(), 2);
        assertAll(
                () -> assertThat(TYPED.order(number, text)).contains(new Order<>(number, text, "x")),
                () -> assertThat(TYPED.order(text, number)).contains(new Order<>(number, text, "x")),
                () -> assertThat(TYPED.order(text, untyped)).contains(new Order<>(text, untyped, null)),
                () -> assertThat(TYPED.order(untyped, number)).contains(new Order<>(number, untyped, null)));
    }
}
