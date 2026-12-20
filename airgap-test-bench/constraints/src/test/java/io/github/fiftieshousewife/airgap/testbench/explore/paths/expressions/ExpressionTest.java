package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExpressionTest {

    @Test
    @DisplayName("A value that reads no parameter is its own value wherever its method is called")
    void keepsAValueThatReadsNoParameter() {
        final Expression read = FieldOf.of("repository", new StaticField("Loans", "INSTANCE"));
        final Expression call = CallOf.builder()
                .owner("Loans")
                .name("find")
                .descriptor("(I)V")
                .receiver(read)
                .arguments(Arrays.asList(new Constant(1), new Unknown("loop")))
                .build();
        assertThat(call.with(ignored -> new Constant(2))).isSameAs(call);
    }

    @Test
    @DisplayName("A value that reads a parameter anywhere inside it has the parameter replaced")
    void replacesAParameterDeepInside() {
        final Expression call = CallOf.builder()
                .owner("Loans")
                .name("find")
                .descriptor("(I)V")
                .arguments(Arrays.asList(new Constant(1), new Arithmetic("+", new Parameter(1), new Constant(1))))
                .build();
        assertAll(
                () -> assertThat(call.readsParameters()).isTrue(),
                () -> assertThat(call.with(ignored -> new Constant(2))).hasToString("Loans.find(1, (2 + 1))"));
    }
}
