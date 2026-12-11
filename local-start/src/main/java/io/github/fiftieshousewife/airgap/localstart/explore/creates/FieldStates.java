package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.SentBody.State;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// The state each field of a create's body is in, and the states it has been in, so it goes through each once at most
final class FieldStates {

    private final Map<String, Set<State>> visited = new HashMap<>();
    private final Map<String, State> current = new HashMap<>();

    void start(final Collection<String> fields, final State state) {
        fields.forEach(field -> {
            visited.put(field, EnumSet.of(state));
            current.put(field, state);
        });
    }

    // Whether the field went to the state, which it hadn't been in before
    boolean enter(final String field, final State state) {
        if (!visited.computeIfAbsent(field, ignored -> EnumSet.noneOf(State.class)).add(state)) {
            return false;
        }
        current.put(field, state);
        return true;
    }

    boolean isIn(final String field, final State state) {
        return current.get(field) == state;
    }

    List<String> in(final Collection<State> states) {
        return current.entrySet().stream().filter(field -> states.contains(field.getValue())).map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }
}
