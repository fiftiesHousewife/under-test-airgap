package io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;
import lombok.With;

/**
 * A try's response, as the check reads it: its status, its body for the fields an error names, and whether its request
 * broke a unique key, so an error is about the run's data rather than the fields sent.
 */
@Value
@AllArgsConstructor(access = AccessLevel.PACKAGE)
public class Answer {

    int status;
    String body;
    @With boolean uniqueKeyBroken;

    /**
     * @param status the response's status
     * @param body its body, empty if it had none
     * @return the answer
     */
    public static Answer of(final int status, final String body) {
        return new Answer(status, body, false);
    }

    // Takes status, the response's status. Returns the answer with no body.
    static Answer of(final int status) {
        return new Answer(status, "", false);
    }
}
