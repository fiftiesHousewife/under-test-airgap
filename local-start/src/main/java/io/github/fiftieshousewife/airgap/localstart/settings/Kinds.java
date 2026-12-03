package io.github.fiftieshousewife.airgap.localstart.settings;

import java.util.List;

// A system's kind from its address's scheme: the agent reports a database it never reached as host-lookup and tcp,
// so the kind comes from the list's address, not from the call.
final class Kinds {

    private static final String[][] BY_SCHEME = {{"jdbc", "database"}, {"http", "http"}, {"https", "http"},
        {"smtp", "mail"}, {"smtps", "mail"}, {"ldap", "directory"}, {"ldaps", "directory"}};

    private Kinds() {
    }

    // Folds A to Z only: schemes and host names are ASCII, and Unicode's case rules hold surprises.
    static String lower(final String text) {
        final char[] letters = text.toCharArray();
        for (int i = 0; i < letters.length; i++) {
            letters[i] = letters[i] >= 'A' && letters[i] <= 'Z' ? (char) (letters[i] + ('a' - 'A')) : letters[i];
        }
        return new String(letters);
    }

    // Returns the kind of the first address whose scheme says one, or null
    static String fromAddresses(final List<String> addresses) {
        for (final String address : addresses) {
            final String scheme = lower(address.split(":", 2)[0]);
            for (final String[] known : BY_SCHEME) {
                if (known[0].equals(scheme)) {
                    return known[1];
                }
            }
        }
        return null;
    }
}
