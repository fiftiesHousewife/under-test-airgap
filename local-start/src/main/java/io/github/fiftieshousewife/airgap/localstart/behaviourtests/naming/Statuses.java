package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import java.util.HashMap;
import java.util.Map;

// A status's reason, for a test's display name, and the words a test's name ends with when it isn't a success:
// the response, AndRespondsNotFound
public final class Statuses {

    private static final Map<Integer, String> REASONS = new HashMap<>();
    private static final Map<Integer, String> OUTCOMES = new HashMap<>();

    static {
        reason(200, "OK", "");
        reason(201, "Created", "");
        reason(204, "No Content", "");
        reason(400, "Bad Request", "AndRespondsBadRequest");
        reason(401, "Unauthorized", "AndRespondsUnauthorized");
        reason(403, "Forbidden", "AndRespondsForbidden");
        reason(404, "Not Found", "AndRespondsNotFound");
        reason(405, "Method Not Allowed", "AndRespondsMethodNotAllowed");
        reason(409, "Conflict", "AndRespondsConflict");
        reason(415, "Unsupported Media Type", "AndRespondsUnsupportedMediaType");
        reason(500, "Internal Server Error", "");
    }

    private Statuses() {
    }

    private static void reason(final int status, final String reason, final String outcome) {
        REASONS.put(status, reason);
        OUTCOMES.put(status, outcome);
    }

    // "200 OK", or the number alone for a status with no reason here
    public static String shown(final int status) {
        final String reason = REASONS.get(status);
        return reason == null ? String.valueOf(status) : status + " " + reason;
    }

    public static boolean isServerError(final int status) {
        return status >= 500;
    }

    // Nothing for a success or a redirect; else what happened, in words
    static String outcome(final int status) {
        if (isServerError(status)) {
            return "AndFailsWithAServerError";
        }
        if (status < 400) {
            return "";
        }
        final String known = OUTCOMES.get(status);
        return known == null ? "AndResponds" + status : known;
    }
}
