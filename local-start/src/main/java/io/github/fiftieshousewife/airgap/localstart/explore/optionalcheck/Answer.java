package io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck;

import lombok.Value;

/** A try's response, as the check reads it: its status, and its body for the fields an error names. */
@Value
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

    /**
     * @param status the response's status
     * @return the answer with no body
     */
    public static Answer of(final int status) {
        return new Answer(status, "");
    }
}
