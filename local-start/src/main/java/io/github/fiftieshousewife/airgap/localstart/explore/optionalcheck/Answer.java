package io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;

/** A try's response, as the check reads it: its status, and its body for the fields an error names. */
@Value
@AllArgsConstructor(access = AccessLevel.PACKAGE)
public class Answer {

    int status;
    String body;

    /**
     * @param status the response's status
     * @param body its body, empty if it had none
     * @return the answer
     */
    public static Answer of(final int status, final String body) {
        return new Answer(status, body);
    }

    // Takes status, the response's status. Returns the answer with no body.
    static Answer of(final int status) {
        return new Answer(status, "");
    }
}
