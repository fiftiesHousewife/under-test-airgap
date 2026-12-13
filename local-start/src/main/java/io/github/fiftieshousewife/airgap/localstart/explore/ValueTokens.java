package io.github.fiftieshousewife.airgap.localstart.explore;

import java.util.LinkedHashMap;
import java.util.Map;

// The token a behaviour's request holds in place of a value the explore settings give, such as a login's,
// {given.<name>}, which a test fills from the settings when it runs.
final class ValueTokens {

    private final Map<String, String> settings;

    private ValueTokens(final Map<String, String> settings) {
        this.settings = settings;
    }

    static ValueTokens given(final Map<String, String> settings) {
        return new ValueTokens(settings);
    }

    boolean isGiven(final String name, final String value) {
        return value.equals(settings.get(name));
    }

    // Each of the values the settings give, with its token, to write a request made elsewhere with the tokens
    Map<String, String> tokensOf(final Map<String, String> values) {
        final Map<String, String> tokens = new LinkedHashMap<>();
        values.forEach((name, value) -> {
            if (isGiven(name, value)) {
                tokens.put(value, RequestSent.given(name));
            }
        });
        return tokens;
    }

    // The value's token, or null if a test sends it as written
    String tokenFor(final String name, final String value) {
        return isGiven(name, value) ? RequestSent.given(name) : null;
    }
}
