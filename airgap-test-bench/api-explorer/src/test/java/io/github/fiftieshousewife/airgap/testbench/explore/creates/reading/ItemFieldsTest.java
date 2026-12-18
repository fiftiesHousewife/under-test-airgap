package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ItemFieldsTest {

    private static final String TOGETHER = "registeredTableName and data parameters must be present in each list items "
            + "in datatables";

    private static List<String> shown(final List<Rule> rules) {
        return rules.stream()
                .map(rule -> rule.getFieldPath() + " " + rule.getKeyword()
                        + (rule.getOnlyWhen() == null ? "" : " when " + rule.getOnlyWhen().shown()))
                .collect(Collectors.toList());
    }

    @Test
    @DisplayName("Two fields each item must hold together are each needed while the other is sent")
    void needsEachFieldOfAnItemWhileTheOtherIsSent() {
        assertThat(shown(ItemFields.of(TOGETHER, List.of("datatables[].registeredTableName", "datatables[].data"),
                "POST /clients"))).containsExactly(
                "datatables[].data required when datatables[].registeredTableName sent",
                "datatables[].registeredTableName required when datatables[].data sent");
    }

    @Test
    @DisplayName("A field of an item whose partner the create has no path for is left out")
    void leavesOutAFieldWhosePartnerTheCreateCannotSend() {
        assertThat(shown(ItemFields.of(TOGETHER, List.of("datatables.registeredTableName"), "POST /clients")))
                .containsExactly("datatables.registeredTableName notTaken");
    }

    @Test
    @DisplayName("A message about fields that aren't held together gives no rule")
    void readsNoRuleFromOtherMessages() {
        assertThat(ItemFields.of("name and code are invalid", List.of("name", "code"), "POST /codes")).isEmpty();
    }
}
