package io.github.fiftieshousewife.airgap.testbench.explore.paths;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Arithmetic;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Merged;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.ParsedJson;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PrunedTest {

    @Test
    @DisplayName("A read of JSON parsed from a large text keeps its reads and the parameter it was parsed from")
    void keepsAReadOfJsonParsedFromALargeText() {
        Expression built = new Parameter(3);
        for (int each = 0; each < 200; each++) {
            built = CallOf.builder()
                    .owner("a/Builder")
                    .name("with")
                    .descriptor("(I)La/Builder;")
                    .receiver(built)
                    .arguments(Arrays.asList(new Constant(each)))
                    .build();
        }
        final Expression read = new JsonRead(new Constant("charges"), new ParsedJson(built), false);
        assertThat(Pruned.of(new JsonRead(new Constant("amount"), read, false), 3))
                .hasToString("json(p3)[\"charges\"][\"amount\"]");
    }

    @Test
    @DisplayName("A merge of a body field with a long derivation keeps the field and cuts the derivation")
    void keepsAFieldMergedWithALongDerivation() {
        final Expression field = new JsonRead(new Constant("date"), new ParsedJson(new Parameter(1)), false);
        Expression derived = new Constant(0);
        for (int each = 0; each < 200; each++) {
            derived = new Arithmetic("+", derived, new Constant(each));
        }
        final Expression pruned = Pruned.of(new Merged(Arrays.asList(field, derived)), 40);
        assertAll(
                () -> assertThat(((Merged) pruned).getValues().get(0)).isEqualTo(field),
                () -> assertThat(Sizes.exceeds(pruned, 40)).isFalse());
    }

    @Test
    @DisplayName("A call too large keeps its method, and a value within the bound is kept as it is")
    void keepsACallsMethodAndASmallValue() {
        final Expression small = new Constant(1);
        Expression argument = new Constant(0);
        for (int each = 0; each < 200; each++) {
            argument = new Arithmetic("+", argument, small);
        }
        final CallOf call = CallOf.builder()
                .owner("a/B")
                .name("of")
                .descriptor("(I)I")
                .arguments(Arrays.asList(argument))
                .build();
        assertAll(
                () -> assertThat(((CallOf) Pruned.of(call, 40)).getName()).isEqualTo("of"),
                () -> assertThat(Pruned.of(small, 40)).isSameAs(small));
    }
}
