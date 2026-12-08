package io.github.fiftieshousewife.airgap.localstart.explore;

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

    // The value's token, or null if a test sends it as written
    String tokenFor(final String name, final String value) {
        return isGiven(name, value) ? RequestSent.given(name) : null;
    }
}
