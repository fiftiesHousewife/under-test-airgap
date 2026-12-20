package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.FieldOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FieldPathTest {

    @Test
    @DisplayName("A read by name from a command object made from the request is the body's field of that name")
    void readsAFieldOfACommandObjectAsTheBodys() {
        final JsonRead read = new JsonRead(new Constant("repaymentEvery"), FieldOf.of("parsedCommand", CallOf.builder()
                .owner("a/JsonCommand")
                .name("from")
                .descriptor("(Ljava/lang/String;)La/JsonCommand;")
                .arguments(Collections.singletonList(new Parameter(3)))
                .build()), false);
        assertThat(FieldPath.of(read)).hasValueSatisfying(path -> assertThat(path).hasToString("repaymentEvery"));
    }
}
