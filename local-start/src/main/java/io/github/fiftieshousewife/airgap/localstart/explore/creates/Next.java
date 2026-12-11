package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.Collections;
import java.util.Map;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;

/**
 * What a create does after a try: send another body, wait on a table that holds no row, or end, with a row made or
 * with the failure's text.
 */
@Value
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Next {

    /** What the create does next. */
    public enum Step { SEND, WAIT, MADE, STOPPED }

    Step step;
    Map<String, String> body;
    String text;

    static Next send(final Map<String, String> body) {
        return new Next(Step.SEND, body, "");
    }

    static Next waitOn(final String table) {
        return new Next(Step.WAIT, Collections.<String, String>emptyMap(), table);
    }

    static Next made() {
        return new Next(Step.MADE, Collections.<String, String>emptyMap(), "");
    }

    static Next stopped(final String failure) {
        return new Next(Step.STOPPED, Collections.<String, String>emptyMap(), failure);
    }
}
