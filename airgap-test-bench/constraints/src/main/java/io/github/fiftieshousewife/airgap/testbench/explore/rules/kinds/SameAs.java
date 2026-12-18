package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;

// That a field equals another, whose path the rule holds: a body meets it where the two fields hold one value, and
// can't be judged where either isn't sent
final class SameAs implements Kind {

    @Override
    public Verdict verdict(final Held rule, final RequestValues values) {
        return Verdict.of(Sent.valueToCheck(rule, values)
                .flatMap(value -> values.valueOf(FieldPath.of(rule.getValues().get(0))).map(value::equals)));
    }
}
