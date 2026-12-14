package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.SentBody.State;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

// After a failure that changed nothing, before falling back: each field sent its example or its marker whose
// documented set holds other values is sent each of them in turn, the rest of the body kept, as a value that takes
// another branch of the application's code may skip the check that failed. Once a field's values are spent it is sent
// its first value again, and the next field is tried. The fields are taken once, at the first such failure, in the
// body's order
final class OtherValues {

    private final Map<String, Deque<String>> left = new LinkedHashMap<>();
    private final Map<String, String> first = new LinkedHashMap<>();
    private final Map<String, State> firstState = new LinkedHashMap<>();
    private SentBody sent;

    // Whether a field was sent another of its values, or its first again with another to follow
    boolean next(final SentBody body, final Map<String, Field> fields) {
        if (sent == null) {
            sent = body;
            take(fields);
        }
        while (!left.isEmpty()) {
            final String field = left.keySet().iterator().next();
            final String value = left.get(field).poll();
            if (value == null) {
                left.remove(field);
                sentInstead(field, firstState.get(field), first.get(field));
            } else if (sentInstead(field, State.OTHER, value)) {
                return true;
            }
        }
        return false;
    }

    private boolean sentInstead(final String field, final State state, final String value) {
        sent.states().reopen(field, state);
        return sent.moveTo(field, state, value);
    }

    private void take(final Map<String, Field> fields) {
        sent.states().in(EnumSet.of(State.EXAMPLE, State.MARKER)).forEach(name -> Optional.ofNullable(fields.get(name))
                .filter(field -> field.getAllowed().size() > 1).ifPresent(field -> {
                    final String value = sent.values().get(name);
                    final Deque<String> others = new ArrayDeque<>(field.getAllowed());
                    others.remove(value);
                    left.put(name, others);
                    first.put(name, value);
                    firstState.put(name, sent.states().isIn(name, State.EXAMPLE) ? State.EXAMPLE : State.MARKER);
                }));
    }
}
