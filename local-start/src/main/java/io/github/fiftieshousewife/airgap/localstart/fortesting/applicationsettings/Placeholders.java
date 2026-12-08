package io.github.fiftieshousewife.airgap.localstart.fortesting.applicationsettings;

import java.util.Map;

// A Spring setting's value as the start saw it: each ${NAME} or ${NAME:default} in it filled from the start's
// environment, or else its default; one with neither is left as written.
final class Placeholders {

    private static final String OPEN = "${";

    private Placeholders() {
    }

    static String filled(final String value, final Map<String, String> environment) {
        final StringBuilder filled = new StringBuilder();
        int from = 0;
        int open = value.indexOf(OPEN);
        while (open >= 0 && value.indexOf('}', open) > 0) {
            final int close = value.indexOf('}', open);
            filled.append(value, from, open).append(fillOf(value.substring(open + 2, close), environment, value
                    .substring(open, close + 1)));
            from = close + 1;
            open = value.indexOf(OPEN, from);
        }
        return filled.append(value.substring(from)).toString();
    }

    // The environment's value for the placeholder's name, else its default, else the placeholder as written
    private static String fillOf(final String inside, final Map<String, String> environment, final String written) {
        final int colon = inside.indexOf(':');
        final String set = environment.get(colon < 0 ? inside : inside.substring(0, colon));
        if (set != null) {
            return set;
        }
        return colon < 0 ? written : inside.substring(colon + 1);
    }
}
