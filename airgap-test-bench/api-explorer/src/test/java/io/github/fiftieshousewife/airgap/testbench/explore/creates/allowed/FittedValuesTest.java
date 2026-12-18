package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.FieldValuesTest.BODY;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.FieldValuesTest.TERM;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.FieldValuesTest.rule;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.FieldValuesTest.valuesOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.Fit;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.Fitted;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FittedValuesTest {

    @Test
    @DisplayName("A value sent says how it was fitted: as proposed, cut to a limit, or one of the field's allowed "
            + "values")
    void saysHowEachValueWasFitted() {
        assertAll(
                () -> assertThat(valuesOf(rule("maxLength", "9")).toSend(TERM, "4417", BODY))
                        .contains(Fitted.of("4417", Fit.AS_PROPOSED)),
                () -> assertThat(valuesOf(rule("maxLength", "3")).toSend(TERM, "abcdef", BODY))
                        .contains(Fitted.of("abc", Fit.RESHAPED)),
                () -> assertThat(valuesOf(rule("enum", "A")).toSend(TERM, "4417", BODY))
                        .contains(Fitted.of("A", Fit.ALLOWED_VALUE)));
    }
}
