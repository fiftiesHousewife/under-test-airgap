package io.github.fiftieshousewife.airgap.dialects.calls;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.Getter;

/**
 * What a stand-in answers a call to one stored procedure with: its name as the application calls it, its parameters'
 * names and directions in order, and its cases, tried in order.
 */
@Getter
public final class Stub {

    private final String procedure;
    private final List<String[]> parameters = new ArrayList<>();
    private final List<StubCase> cases = new ArrayList<>();

    Stub(final String procedure) {
        this.procedure = procedure;
    }

    /**
     * @param given each in parameter's value the call gave, by name, as text
     * @return the first case that answers it; null if none does
     */
    public StubCase caseFor(final Map<String, String> given) {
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
