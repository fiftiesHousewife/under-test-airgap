package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.Map;
import java.util.TreeSet;

// Which behaviours become tests: only successes, a 2xx or a redirect followed to one, since a test of what the
// application does is what a change must keep; and of those, one for each outcome in a class: the same status and the
// same tables written are the same outcome, whatever values were sent
public final class Outcomes {

    private static final int SUCCESS = 200;
    private static final int CLIENT_ERROR = 400;

    private Outcomes() {
    }

    public static boolean isSuccess(final Map<?, ?> behaviour) {
        final int status = Values.number(behaviour, "status", 0);
        return status >= SUCCESS && status < CLIENT_ERROR;
    }

    // The key two behaviours of one class share when they are the same outcome, so only the first is kept
    public static String key(final Map<?, ?> behaviour) {
        return Values.number(behaviour, "status", 0) + " " + new TreeSet<>(Values.texts(behaviour, "writes"));
    }
}
