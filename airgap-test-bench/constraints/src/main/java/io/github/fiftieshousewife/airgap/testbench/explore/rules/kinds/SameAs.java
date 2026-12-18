package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import java.util.Map;
import java.util.Optional;

// That a field equals another, whose path the rule holds: a body meets it where the two fields hold one value, and
// can't be judged where either isn't sent
final class SameAs implements Kind {

    @Override
    public Verdict verdict(final Held rule, final Map<String, String> body) {
        return Verdict.of(Sent.valueToCheck(rule, body)
                .flatMap(value -> Optional.ofNullable(body.get(rule.getValues().get(0))).map(value::equals)));
    }
}
