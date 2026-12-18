package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.FailureText;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.SentBody.State;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.SentValue;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.ValueSource;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// After a failure that changed nothing, before falling back: each field at the body's top level sent its example or
// its marker whose documented set holds other values is sent each of them in turn, the rest of the body kept, as a
// value that takes another branch of the application's code may skip the check that failed. Once a field's values are
// spent it is sent its first value again, and the next field is tried. The fields are taken in the body's order at
// each failure not met before, at most MOST_SWEEPS times a create, as a value no use against one check may pass
// another; each time at most MOST_VALUES values are sent, as a body may hold many such fields. A field inside an
// object or a list's items is left as it is: a list of whole records holds dozens
final class OtherValues {

    private static final int MOST_VALUES = 8;
    private static final int MOST_SWEEPS = 3;
    private final Set<String> failures = new HashSet<>();
    private final Map<String, Deque<String>> left = new LinkedHashMap<>();
    private final Map<String, SentValue> first = new LinkedHashMap<>();
    private final Map<String, State> firstState = new LinkedHashMap<>();
    private final SentBody sent;
    private final Map<String, Field> fields;
    private int values;

    OtherValues(final SentBody sent, final Map<String, Field> fields) {
        this.sent = sent;
        this.fields = fields;
    }

    // Whether a field was sent another of its values, or its first again with another to follow
    boolean next(final String failure) {
        if (failures.size() < MOST_SWEEPS && failures.add(FailureText.withoutTimes(failure))) {
            take();
        }
        return values < MOST_VALUES && sentNext();
    }

    private boolean sentNext() {
        while (!left.isEmpty()) {
            final Map.Entry<String, Deque<String>> next = left.entrySet().iterator().next();
            final String field = next.getKey();
            final String value = next.getValue().poll();
            if (value == null) {
                left.remove(field);
                sentInstead(field, firstState.get(field), first.get(field));
            } else if (sentInstead(field, State.OTHER, SentValue.of(value, ValueSource.OTHER))) {
                values++;
                return true;
            }
        }
        return false;
    }

    private boolean sentInstead(final String field, final State state, final SentValue value) {
        sent.states().reopen(field, state);
        return sent.moveTo(field, state, value);
    }

    private void take() {
        left.clear();
        values = 0;
        sent.states().in(EnumSet.of(State.EXAMPLE, State.MARKER)).forEach(name -> Optional.of(closedSet(name))
                .filter(closed -> fields.containsKey(name) && closed.size() > 1 && name.indexOf('.') < 0)
                .ifPresent(closed -> {
                    final String value = sent.values().get(name);
                    final Deque<String> others = new ArrayDeque<>(closed);
                    others.remove(value);
                    left.put(name, others);
                    first.put(name, sent.sentValues().get(name));
                    firstState.put(name, sent.states().isIn(name, State.EXAMPLE) ? State.EXAMPLE : State.MARKER);
                }));
    }

    private List<String> closedSet(final String name) {
        return sent.firstBody().rules().effectiveRule(name, RuleKind.ENUM, sent.values())
                .map(Rule::getValues)
                .orElse(Collections.emptyList());
    }
}
