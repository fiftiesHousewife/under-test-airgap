package io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck;

import java.util.LinkedHashMap;
import java.util.Map;

// A route's last try that failed: the values it sent, the application's error, and whether it broke a unique key. A
// coverage chop settles a rejection on the control that follows the failure, a 2xx, so the rejection takes its values
// and its error from this try
final class FailedTry {

    private Map<String, String> sent;
    private String message;
    private boolean uniqueKeyBroken;

    void note(final Answer answer, final Map<String, String> values) {
        if (answer.getStatus() / 100 != 2) {
            sent = new LinkedHashMap<>(values);
            message = answer.getBody();
            uniqueKeyBroken = answer.isUniqueKeyBroken();
        }
    }

    Map<String, String> sentOr(final Map<String, String> settling) {
        return sent == null ? settling : sent;
    }

    String messageOr(final String settling) {
        return message == null ? settling : message;
    }

    boolean isUniqueKeyBroken() {
        return uniqueKeyBroken;
    }
}
