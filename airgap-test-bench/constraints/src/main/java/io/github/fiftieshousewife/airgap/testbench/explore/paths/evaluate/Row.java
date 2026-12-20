package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Value;
import java.beans.Introspector;
import java.util.Map;
import java.util.regex.Pattern;

// A row the chain made, read through its getters and fields as what its create request sent under the same name; a
// date as the date it names in the create's own format
final class Row {

    private static final Pattern ACCESSOR = Pattern.compile("^(get|is)(?=[A-Z])");
    private final Map<String, Object> sent;

    Row(final Map<String, Object> sent) {
        this.sent = sent;
    }

    Value member(final String member) {
        final String name = Introspector.decapitalize(ACCESSOR.matcher(member).replaceFirst(""));
        if (!sent.containsKey(name)) {
            return Value.undecided();
        }
        final Object value = sent.get(name);
        return Value.of(BodyDates.read(value, sent).map(Object.class::cast).orElse(value));
    }
}
