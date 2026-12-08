package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.HashMap;
import java.util.Map;

// How a behaviour that isn't a success went, as the words of its test's name: a 400 with the field its response named
// as rejected for it, if it was sent, or without it, if not; another client error, a server error, or no response.
// Empty for a success or a redirect.
public final class Outcomes {

    private static final Map<Integer, String> CLIENT_ERRORS = new HashMap<>();

    static {
        CLIENT_ERRORS.put(400, "isRejectedAsABadRequest");
        CLIENT_ERRORS.put(401, "isUnauthorized");
        CLIENT_ERRORS.put(403, "isForbidden");
        CLIENT_ERRORS.put(404, "isNotFound");
        CLIENT_ERRORS.put(405, "isNotAllowed");
        CLIENT_ERRORS.put(409, "isInConflict");
        CLIENT_ERRORS.put(415, "isOfAnUnsupportedMediaType");
    }

    private Outcomes() {
    }

    static String of(final Map<?, ?> behaviour) {
        final int status = Values.number(behaviour, "status", 0);
        if (status == 0) {
            return "getsNoResponse";
        }
        if (Statuses.isServerError(status)) {
            return "failsWithAServerError";
        }
        return status < 400 ? "" : clientError(behaviour, status);
    }

    private static String clientError(final Map<?, ?> behaviour, final int status) {
        final String reason = Values.text(behaviour, "reason", "");
        if (status == 400 && !reason.isEmpty()) {
            return (isSent(behaviour, reason) ? "isRejectedForIts" : "isRejectedWithout") + Words.of(reason);
        }
        return CLIENT_ERRORS.getOrDefault(status, "isRejectedAsAClientError");
    }

    // What tells this behaviour apart from another with the same outcome: the names of the values it sent
    static String sending(final Map<?, ?> behaviour) {
        final StringBuilder with = new StringBuilder();
        Values.map(behaviour, "values").keySet().forEach(name -> with.append(with.length() == 0 ? "With" : "And")
                .append(Words.of(String.valueOf(name))));
        return with.toString();
    }

    // The key two behaviours of one class share when they are the same outcome, so only the first is kept
    public static String key(final Map<?, ?> behaviour) {
        final String reason = Values.text(behaviour, "reason", "");
        return Values.number(behaviour, "status", 0) + " " + reason + " " + isSent(behaviour, reason);
    }

    private static boolean isSent(final Map<?, ?> behaviour, final String field) {
        return Values.map(behaviour, "values").containsKey(field) || Values.texts(behaviour, "given").contains(field);
    }
}
