package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.SentBody.State;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// The state each field of a create's body is in, and the states it has been in, so it goes through each once at most;
// whether it is required, and the lookup it was left out after, if it was
final class FieldStates {

    private final Map<String, Set<State>> visited = new HashMap<>();
    private final Map<String, State> current = new HashMap<>();
    private final Set<String> required = new HashSet<>();
    private final Map<String, Lookup> leftOutFor = new HashMap<>();
    private final Map<String, String> offerers = new HashMap<>();

    // The one field holding the value as its marker, of those given, or its example; null if none or several do
    String onlyHolding(final String value, final List<String> markers, final Map<String, String> sending) {
        final List<String> holding = new ArrayList<>(markers);
        in(EnumSet.of(State.EXAMPLE)).stream().filter(field -> value.equals(sending.get(field))).forEach(holding::add);
        return holding.size() == 1 ? holding.get(0) : null;
    }

    // The values whose lookups a try's SQL is read for: each field's marker or example
    Collection<String> traced(final Map<String, String> sending) {
        return in(EnumSet.complementOf(EnumSet.of(State.ROW, State.LEFT_OUT, State.RUN_DATE, State.LATER_DATE)))
                .stream().map(sending::get).filter(Objects::nonNull).collect(Collectors.toList());
    }

    // Where each sent field's value came from, as the state it is in, in lower case; an item a list grew is "item".
    // An offered value says what offered it, where that is known, as "offered by the create's rules"
    Map<String, String> sources(final Collection<String> sent) {
        final Map<String, String> sources = new LinkedHashMap<>();
        sent.forEach(field -> sources.put(field, Optional.ofNullable(current.get(field))
                .map(state -> sourceOf(field, state)).orElse("item")));
        return sources;
    }

    // Keeps what offered the field its value; true, as the move it follows succeeded
    boolean offeredBy(final String field, final String by) {
        offerers.put(field, by);
        return true;
    }

    private String sourceOf(final String field, final State state) {
        final String name = state.name().toLowerCase(Locale.ROOT);
        return state == State.OFFERED && offerers.containsKey(field) ? name + " by " + offerers.get(field) : name;
    }

    // The same, but "fresh row" for a field sent another value than the one it holds, as a fresh row's value stands in
    // for the one it held (see MadeRows)
    Map<String, String> sources(final Map<String, String> sending, final Map<String, String> held) {
        final Map<String, String> sources = sources(sending.keySet());
        sending.forEach((field, value) -> {
            if (held.containsKey(field) && !Objects.equals(value, held.get(field))) {
                sources.put(field, "fresh row");
            }
        });
        return sources;
    }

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
        offerers.remove(field);
        return true;
    }

    // Whether the field entered the state, unless the move would leave its value as it is
    boolean enter(final String field, final State state, final boolean leavesItAsItIs) {
        return !leavesItAsItIs && enter(field, state);
    }

    // Whether a move is an offer of the value the field holds already, once fitted
    static boolean offersTheHeld(final State state, final Optional<String> fitted, final String held) {
        return state == State.OFFERED && fitted.isPresent() && fitted.get().equals(held);
    }

    // The field may enter the state again, as a row it was sent failed a stricter lookup
    void reopen(final String field, final State state) {
        Optional.ofNullable(visited.get(field)).ifPresent(states -> states.remove(state));
    }

    void require(final String field) {
        required.add(field);
    }

    boolean isRequired(final String field) {
        return required.contains(field);
    }

    // The lookup of its marker that found no row, as the field was left out after it
    void leftOutAfter(final String field, final Lookup lookup) {
        leftOutFor.put(field, lookup);
    }

    Optional<Lookup> lookupLeftOutFor(final String field) {
        return Optional.ofNullable(leftOutFor.get(field));
    }

    boolean wasIn(final String field, final State state) {
        return visited.getOrDefault(field, EnumSet.noneOf(State.class)).contains(state);
    }

    boolean isIn(final String field, final State state) {
        return current.get(field) == state;
    }

    List<String> in(final Collection<State> states) {
        return current.entrySet().stream().filter(field -> states.contains(field.getValue())).map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }
}
