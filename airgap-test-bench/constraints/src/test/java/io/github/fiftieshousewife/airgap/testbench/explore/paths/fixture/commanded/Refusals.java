package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

import java.util.List;

public final class Refusals {

    private Refusals() {
    }

    public static String text(final String json) {
        final JsonHelper helper = new JsonHelper();
        return helper.stringNamed("text", helper.parse(json));
    }

    public static void refuse(final boolean refused, final String problem) {
        if (refused) {
            throw new IllegalArgumentException(problem);
        }
    }

    public static boolean has(final List<String> parts, final String wanted) {
        for (final String p : parts) {
            if (wanted.equals(p)) {
                return true;
            }
        }
        return false;
    }
}
