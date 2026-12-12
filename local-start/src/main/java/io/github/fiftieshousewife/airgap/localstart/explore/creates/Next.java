package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.Collections;
import java.util.Map;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;

/**
 * What a create does after a try: send another body; ask for a row for a lookup that no row met; or end, with a
 * row made in a table or with the failure's text.
 */
@Value
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Next {

    /** What the create does next. */
    public enum Step { SEND, NEEDS_ROW, MADE, STOPPED }

    Step step;
    Map<String, String> body;
    String text;
    Lookup needed;

    static Next send(final Map<String, String> body) {
        return new Next(Step.SEND, body, "", null);
    }

    static Next needsRow(final Lookup lookup) {
        return new Next(Step.NEEDS_ROW, Collections.<String, String>emptyMap(), lookup.getTable(), lookup);
    }

    /** @param table the table the create made a row in @return the create's end, with a row made */
    public static Next made(final String table) {
        return new Next(Step.MADE, Collections.<String, String>emptyMap(), table, null);
    }

    /** @param failure the last failure's text @return the create's end, with no row made */
    public static Next stopped(final String failure) {
        return new Next(Step.STOPPED, Collections.<String, String>emptyMap(), failure, null);
    }
}
