package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lists;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

// The list a count names, of two whose fields both end in the words after the count: the one whose path holds the
// sentence's other words
class ListCountTest {

    @Test
    void countsTheListWhosePathHoldsTheSentencesOtherWords() {
        assertThat(ListCount.of("Each provided payment allocation must contain exactly 12 allocation rules, but 1 were"
                + " provided", Arrays.asList("creditAllocation.creditAllocationOrder.creditAllocationRule",
                        "paymentAllocation.paymentAllocationOrder.paymentAllocationRule")))
                .containsOnlyKeys("paymentAllocation.paymentAllocationOrder")
                .containsEntry("paymentAllocation.paymentAllocationOrder", 12);
    }
}
