package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import java.util.Map;
import java.util.Optional;

// That a field is sent: met by any body sending it, and by every body where the rule holds false, as a source that
// says the field is optional. Any value sent meets it
final class Required implements Kind {

    @Override
    public Optional<Boolean> judged(final Held rule, final Map<String, String> body) {
        return Optional.of(rule.getValues().contains("false") || body.get(rule.getFieldPath()) != null);
    }

    @Override
    public boolean isComparedAcrossSources() {
        return false;
    }
}
