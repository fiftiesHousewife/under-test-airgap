package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;
import lombok.With;

/**
 * What a create does after a try: send another body; ask for a row for a lookup that no row met; or end, with a
 * row made in a table, with the failure's text, or blocked by the create of the table its lookup needs a row of, as
 * that create made no row. A create that made a row holds the fields a failure said the application doesn't take and
 * its 2xx was sent without: fields the document lists that it rejects; and the status of its body with only its
 * required fields, sent once after, 0 if none was sent; and the fields its description gives as mandatory that its
 * document doesn't list and nothing reads.
 */
@Value
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Next {

    private static final List<NotTaken> NONE = Collections.emptyList();

    /** What the create does next, each with the word the explorer's results and each endpoint's outcome hold. */
    public enum Step {
        SEND("send"),
        NEEDS_ROW("needs row"),
        SUCCEEDED("succeeded"),
        FAILED("failed"),
        NOT_SENT("not sent");

        private final String text;

        Step(final String text) {
            this.text = text;
        }

        /** @return how the step reads in the explorer's results */
        public String word() {
            return text;
        }
    }

    Step step;
    Map<String, String> body;
    String text;
    Lookup needed;
    @With List<NotTaken> notTaken;
    @With int requiredOnly;
    @With List<String> unreadMandatory;

    /** @param body the next try's body @return the step sending it */
    public static Next send(final Map<String, String> body) {
        return new Next(Step.SEND, body, "", null, NONE, 0, Collections.emptyList());
    }

    /** @param lookup the lookup no row met @return the step asking for a row for it */
    public static Next needsRow(final Lookup lookup) {
        return new Next(Step.NEEDS_ROW, Collections.<String, String>emptyMap(), lookup.getTable(), lookup,
                NONE, 0, Collections.emptyList());
    }

    /** @param table the table the create made a row in @return the create's end, with a row made */
    public static Next made(final String table) {
        return ended(Step.SUCCEEDED, table);
    }

    /** @param create the create, such as {@code POST /clients} @return the create's end, blocked by that create */
    public static Next blocked(final String create) {
        return ended(Step.NOT_SENT, create);
    }

    /** @param failure the last failure's text @return the create's end, with no row made */
    public static Next stopped(final String failure) {
        return ended(Step.FAILED, failure);
    }

    private static Next ended(final Step step, final String text) {
        return new Next(step, Collections.<String, String>emptyMap(), text, null, NONE, 0, Collections.emptyList());
    }

    /** @return whether the create made a row */
    public boolean isMade() {
        return step == Step.SUCCEEDED;
    }
}
