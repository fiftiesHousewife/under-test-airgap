package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.Collection;

// The start of the path every create's address shares, such as /api/v1, as METHOD /path: left out of the console
final class SharedStart {

    private SharedStart() {
    }

    // The shared start, up to its last slash; empty for none
    static String of(final Collection<String> creates) {
        String shared = null;
        for (final String create : creates) {
            final String path = pathOf(create);
            shared = shared == null ? path : common(shared, path);
        }
        return shared == null ? "" : shared.substring(0, Math.max(0, shared.lastIndexOf('/')));
    }

    static String without(final String create, final String shared) {
        final String path = pathOf(create);
        final String method = create.substring(0, create.length() - path.length());
        return path.startsWith(shared) && !shared.isEmpty() ? method + path.substring(shared.length()) : create;
    }

    private static String pathOf(final String create) {
        return create.substring(create.indexOf(' ') + 1);
    }

    private static String common(final String one, final String other) {
        int same = 0;
        while (same < Math.min(one.length(), other.length()) && one.charAt(same) == other.charAt(same)) {
            same++;
        }
        return one.substring(0, same);
    }
}
