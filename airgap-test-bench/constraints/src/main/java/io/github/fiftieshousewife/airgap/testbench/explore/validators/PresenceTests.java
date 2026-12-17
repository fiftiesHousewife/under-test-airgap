package io.github.fiftieshousewife.airgap.testbench.explore.validators;

import java.util.regex.Pattern;

/**
 * The readers that test whether a field was sent, rather than read its value, by their method's name: such as
 * {@code has("x")}, {@code parameterExists("x", element)} or {@code parameterHasValue("x", element)}.
 */
public final class PresenceTests {

    private static final Pattern PRESENCE = Pattern.compile(
            "^(?:has|contains)(?![a-z])|(?:[eE]xists?|[pP]resent|HasValue)$");

    private PresenceTests() {
    }

    /**
     * @param reader the name of the method that read the field
     * @return whether it tests that the field was sent
     */
    public static boolean isPresence(final String reader) {
        return reader != null && PRESENCE.matcher(reader).find();
    }
}
