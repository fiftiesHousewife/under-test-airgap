package io.github.fiftieshousewife.airgap.agent.text;

import java.util.List;

/**
 * Whether a text, such as a class's name or a path, starts with any of several prefixes. A plain loop, not a stream:
 * the hooks call it while the JDK may be loading the classes a stream or a lambda needs.
 */
public final class Prefixes {

    private Prefixes() {
    }

    /**
     * @param text the text
     * @param prefixes the prefixes
     * @return true if the text starts with one of them
     */
    public static boolean startsWithAny(final String text, final List<String> prefixes) {
        for (final String prefix : prefixes) {
            if (text.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
