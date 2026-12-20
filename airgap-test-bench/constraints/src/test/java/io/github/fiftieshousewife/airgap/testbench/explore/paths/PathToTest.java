package io.github.fiftieshousewife.airgap.testbench.explore.paths;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Arithmetic;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PathToTest {

    @Test
    @DisplayName("A way in a caller's terms keeps each side of a condition and each value of its site to the bound")
    void keepsLiftedValuesToTheBound() {
        final Expression large = large();
        final PathTo way = new PathTo(
                Collections.singletonList(new Condition("==", new Parameter(1), new Constant(1))),
                Site.builder()
                        .where("Loans.create:12")
                        .failure(new Parameter(1))
                        .arguments(Collections.singletonList(new Parameter(1)))
                        .build());
        final PathTo lifted = way.from(ignored -> large, Collections.emptyList());
        assertAll(
                () -> assertThat(lifted.getConditions().get(0).getLeft().size()).isLessThanOrEqualTo(Pruned.MOST_SIZE),
                () -> assertThat(lifted.getSite().getFailure().size()).isLessThanOrEqualTo(Pruned.MOST_SIZE),
                () -> assertThat(lifted.getSite().getArguments().get(0).size())
                        .isLessThanOrEqualTo(Pruned.MOST_SIZE));
    }

    private static Expression large() {
        Expression sum = new Parameter(2);
        for (int each = 0; each < Pruned.MOST_SIZE; each++) {
            sum = new Arithmetic("+", sum, new Constant(each));
        }
        return sum;
    }
}
