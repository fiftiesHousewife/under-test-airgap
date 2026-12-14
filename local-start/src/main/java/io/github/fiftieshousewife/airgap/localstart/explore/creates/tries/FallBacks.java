package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.FailureText;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.SentBody.State;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

// After a failure changing nothing: a field's other documented values (OtherValues), then the markers the tries didn't
// confirm left out, then only the required fields and those holding a row's id, then only the required ones, as a row a
// lookup found may still be of the wrong kind, then a stop. A fallback that leaves the body as it was is skipped. If
// the failure the first fallback followed comes back once some of the fields it left out are sent their markers again,
// the markers caused it: the fields get their examples, as an order that must be between 1 and 6 does. A stop on the
// body cut down to its required fields reports the failure the whole body met, as the cut-down body meets failures of
// the explorer's own making
final class FallBacks {

    private final SentBody sent;
    private final OtherValues others;
    private final Map<String, Field> fields;
    private String failure = "";
    private Set<String> leftOut = Collections.emptySet();
    private String whole = "";
    private int count;
    private int sinceCutDown;

    FallBacks(final SentBody sent, final OtherValues others, final Map<String, Field> fields) {
        this.sent = sent;
        this.others = others;
        this.fields = fields;
    }

    // At each failed try, before its changes are read: the fields the first fallback left out get their examples if
    // its failure is back
    void examplesIfBack(final String text) {
        sinceCutDown++;
        if (failure.isEmpty() || !failure.equals(FailureText.withoutTimes(text))) {
            return;
        }
        final List<String> back = leftOut.stream().filter(field -> sent.states().isIn(field, State.MARKER_AGAIN))
                .collect(Collectors.toList());
        back.forEach(field -> ExampleOrOut.of(sent, field, fields.get(field).getExample()));
    }

    Next after(final String text, final Supplier<Map<String, String>> body) {
        if (others.next(text) || shownToWork(text)) {
            return Next.send(body.get());
        }
        final List<String> optional = body.get().keySet().stream().filter(this::droppable)
                .collect(Collectors.toList());
        if (count > 3 || optional.isEmpty()) {
            return Next.stopped(stopText(text));
        }
        cutDown(optional, text);
        return Next.send(body.get());
    }

    // The fields left out, and the failure the whole body met kept from the first cut-down
    private void cutDown(final List<String> optional, final String text) {
        optional.forEach(sent::drop);
        whole = whole.isEmpty() ? text : whole;
        sinceCutDown = 0;
    }

    private String stopText(final String text) {
        return whole.isEmpty() || sinceCutDown != 1 ? text : whole;
    }

    private boolean droppable(final String field) {
        return !sent.states().isRequired(field) && (count > 2 || !sent.states().isIn(field, State.ROW));
    }

    // The first fallback, unless leaving out the markers the tries didn't confirm leaves the body as it was
    private boolean shownToWork(final String text) {
        count++;
        if (count == 1) {
            final Map<String, String> before = new HashMap<>(sent.values());
            failure = FailureText.withoutTimes(text);
            leftOut = new HashSet<>(sent.held().unconfirmed().keySet());
            sent.keepUniqueMarkers();
            if (!sent.values().equals(before)) {
                return true;
            }
        }
        count = Math.max(count, 2);
        return false;
    }
}
