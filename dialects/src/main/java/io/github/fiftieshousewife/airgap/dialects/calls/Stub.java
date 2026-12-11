package io.github.fiftieshousewife.airgap.dialects.calls;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.Getter;

/**
 * What a stand-in answers a call to one stored procedure with: its name as the application calls it, its parameters'
 * names and directions in order, and its cases, tried in order.
 */
@Getter(AccessLevel.PACKAGE)
public final class Stub {

    private final String procedure;
    private final List<String[]> parameters = new ArrayList<>();
    private final List<StubCase> cases = new ArrayList<>();

    private final boolean kept;

    Stub(final String procedure) {
        this(procedure, true);
    }

    private Stub(final String procedure, final boolean kept) {
        this.procedure = procedure;
        this.kept = kept;
    }

    /**
     * @param procedure a procedure called with no stub
     * @return a stub with no cases, so a call to it is answered, its setters seen, and fails when run, naming it
     */
    public static Stub none(final String procedure) {
        return new Stub(procedure, false);
    }

    // Why no case answered a call, as the error says
    String unanswered() {
        return kept ? "airgap: no case of the stub for " + procedure + " answers this call; add one to"
                + " testing/airgap-procedures/ whose when its values match, or one with no when"
                : "airgap: no stub for " + procedure + " in testing/airgap-procedures/; the local-start loop drafts"
                + " one after the start";
    }

    // Takes given, each in parameter's value the call gave, by name, as text. Returns the first case that answers it;
    // null if none does.
    StubCase caseFor(final Map<String, String> given) {
        return cases.stream().filter(each -> each.matches(given)).findFirst().orElse(null);
    }

    // Whether it is a function's: a case gives a status, or rows into return
    boolean isFunction() {
        return returnsCursor() || cases.stream().anyMatch(each -> each.getStatus() != null);
    }

    // Whether a case gives rows into return, a function's cursor
    boolean returnsCursor() {
        return cases.stream().anyMatch(each -> each.getAnswers().stream()
                .anyMatch(answer -> "return".equals(answer.getInto())));
    }
}
