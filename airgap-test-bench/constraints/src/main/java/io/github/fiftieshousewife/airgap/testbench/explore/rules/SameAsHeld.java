package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

// The other field a field must equal. A field already held equal to one keeps it, and a rule that turns one already
// held round, b equal to a where a must equal b, is passed over, so the two fields settle on one value
final class SameAsHeld {

    private SameAsHeld() {
    }

    static boolean isNew(final Rule rule, final RuleIndex held) {
        if (!rule.is(RuleKind.SAME_AS) || rule.getValues().isEmpty()) {
            return true;
        }
        final String other = rule.getValues().get(0);
        final boolean holdsAnother = held.of(rule.getFieldPath(), RuleKind.SAME_AS).stream()
                .anyMatch(each -> !each.getValues().contains(other));
        return !holdsAnother && held.of(FieldPath.of(other), RuleKind.SAME_AS).stream()
                .noneMatch(each -> each.getValues().contains(rule.getFieldPath().getText()));
    }

    // The other field's value first, so the field is sent it, then the field's own candidates
    static List<String> first(final Optional<Rule> rule, final RequestValues chosen, final List<String> others) {
        final Optional<String> value = rule.flatMap(held -> chosen.valueOf(FieldPath.of(held.getValues().get(0))));
        if (!value.isPresent()) {
            return others;
        }
        final List<String> all = new ArrayList<>(Collections.singletonList(value.get()));
        others.stream().filter(each -> !each.equals(value.get())).forEach(all::add);
        return all;
    }
}
