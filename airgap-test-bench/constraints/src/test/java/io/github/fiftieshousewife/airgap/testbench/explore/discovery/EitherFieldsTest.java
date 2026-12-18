package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RuleSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class EitherFieldsTest {

    @Test
    @DisplayName("Two null checks that fail only together make each field needed only while the other isn't sent")
    void readsAtLeastOneOfTwoFields() throws IOException, AnalyzerException {
        assertThat(PathRulesTest.heldEitherWay("PairedValidator", "either")).containsExactlyInAnyOrder(
                "staffId required [] when clientId not sent", "message required []");
    }

    @Test
    @DisplayName("A rule held under conditions on two other fields stays held only under each")
    void keepsARuleHeldUnderTwoFieldsConditional() {
        final List<Rule> rules = List.of(notTaken(Condition.sent("groupId")), notTaken(Condition.sent("officeId")));

        assertThat(PathRules.heldEitherWay(rules)).isEqualTo(rules);
    }

    @Test
    @DisplayName("A rule held both while a field is sent and while it is left out holds always")
    void holdsARuleNeededEitherWayAlways() {
        assertThat(PathRules.heldEitherWay(List.of(notTaken(Condition.sent("groupId")),
                notTaken(Condition.notSent("groupId"))))).containsExactly(notTaken(null));
    }

    @Test
    @DisplayName("A condition that a field is left out holds only while the body lacks it")
    void meetsANotSentConditionOnlyWithoutTheField() {
        assertThat(List.of(Condition.notSent("clientId").isMetBy(RequestValues.none()),
                Condition.notSent("clientId").isMetBy(RequestValues.of(Map.of("clientId", "1"))),
                Condition.notSent("clientId").onPath("email.clientId").shown()))
                .containsExactly(true, false, "email.clientId not sent");
    }

    private static Rule notTaken(final Condition when) {
        return Rule.builder().fieldPath("clientId").kind(RuleKind.NOT_TAKEN).source(RuleSource.BYTECODE)
                .readAt("validate").onlyWhen(when).build();
    }
}
