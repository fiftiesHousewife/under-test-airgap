package io.github.fiftieshousewife.airgap.agent.comparisons;

import io.github.fiftieshousewife.airgap.agent.Json;
import java.util.List;

// One comparison's line in its request's file, as a JSON array: the place's number, the number of the method whose call
// led to the comparison's method and which call of it that was, the outcome, then, where the values are kept, the
// values compared and the items they were looked for among
final class OutcomeLine {

    private final String start;
    private final String values;

    OutcomeLine(final int place, final List<String> values, final List<String> among) {
        this.start = "[" + place + "," + CallChain.leadingCall() + ",";
        this.values = values == null ? "" : "," + Json.arrayOf(values) + "," + Json.arrayOf(among);
    }

    String with(final String outcome) {
        return start + Json.quote(outcome) + values + "]";
    }
}
