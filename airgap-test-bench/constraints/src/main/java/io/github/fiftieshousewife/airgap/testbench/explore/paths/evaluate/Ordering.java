package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Value;
import java.util.List;
import java.util.Optional;

// The order of a receiver and a call's one argument, where both are of one comparable type, as two dates are
final class Ordering {

    private Ordering() {
    }

    @SuppressWarnings("unchecked")
    static Optional<Integer> of(final Object receiver, final List<Value> arguments) {
        final Object other = arguments.size() == 1 ? arguments.get(0).held().orElse(null) : null;
        if (!(receiver instanceof Comparable) || other == null || !receiver.getClass().equals(other.getClass())) {
            return Optional.empty();
        }
        return Optional.of(((Comparable<Object>) receiver).compareTo(other));
    }
}
