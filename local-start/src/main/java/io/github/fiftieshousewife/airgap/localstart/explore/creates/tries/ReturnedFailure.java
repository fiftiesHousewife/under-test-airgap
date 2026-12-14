package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.FailureText;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.SentBody.State;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// The failure the fallback left out the unconfirmed markers after, and the fields it left out. If the same failure
// comes back once some of those fields are sent their markers again, the markers caused it: the fields get their
// examples, as an order that must be between 1 and 6 does
final class ReturnedFailure {

    private String failure = "";
    private Set<String> leftOut = Collections.emptySet();

    // Whether leaving out the markers the tries didn't confirm changed the body
    boolean fellBack(final String text, final SentBody sent) {
        final Map<String, String> before = new HashMap<>(sent.values());
        failure = FailureText.withoutTimes(text);
        leftOut = new HashSet<>(sent.held().unconfirmed().keySet());
        sent.keepUniqueMarkers();
        return !sent.values().equals(before);
    }

    void examplesIfBack(final String text, final SentBody sent, final Map<String, Field> fields) {
        if (failure.isEmpty() || !failure.equals(FailureText.withoutTimes(text))) {
            return;
        }
        final List<String> back = leftOut.stream().filter(field -> sent.states().isIn(field, State.MARKER_AGAIN))
                .collect(Collectors.toList());
        back.forEach(field -> ExampleOrOut.of(sent, field, fields.get(field).getExample()));
    }
}
