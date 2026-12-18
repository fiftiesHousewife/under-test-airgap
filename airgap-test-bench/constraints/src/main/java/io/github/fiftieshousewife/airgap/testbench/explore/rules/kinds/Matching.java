package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

// A regular expression a field's value must hold a match for. A value chosen is judged by it; a body sent is not, as
// a pattern read from a message may be the application's own and not Java's. An expression Java can't read judges
// nothing
final class Matching implements Kind {

    @Override
    public boolean isMetBy(final Held rule, final RequestValues values) {
        final String value = values.valueOf(rule.getFieldPath()).orElse(null);
        try {
            return value == null || rule.getValues().isEmpty()
                    || Pattern.compile(rule.getValues().get(0)).matcher(value).find();
        } catch (PatternSyntaxException unreadable) {
            return true;
        }
    }

    @Override
    public boolean isLimit() {
        return true;
    }
}
