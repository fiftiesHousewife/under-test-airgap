package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// The body a create sends next: each field's value, the markers it still holds, the states each field has been in,
// so a field goes through each state once at most, and the fields the try being chosen changed
final class SentBody {

    enum State { MARKER, EXAMPLE, ROW, LEFT_OUT }

    private final Map<String, String> sending;
    private final Map<String, String> markers = new HashMap<>();
    private final Map<String, Set<State>> visited = new HashMap<>();
    private final Map<String, State> current = new HashMap<>();
    private final Set<String> changedInTry = new LinkedHashSet<>();
    private final Set<String> required = new HashSet<>();
    private final Set<String> unique = new HashSet<>();
    private final Map<String, Lookup> leftOutFor = new HashMap<>();

    SentBody(final FirstBody first) {
        this.sending = new LinkedHashMap<>(first.values());
        markers.putAll(first.markers());
        first.markers().keySet().forEach(name -> {
            visited.put(name, EnumSet.of(State.MARKER));
            current.put(name, State.MARKER);
        });
    }

    Map<String, String> values() {
        return new LinkedHashMap<>(sending);
    }

    boolean sends(final String field) {
        return sending.containsKey(field);
    }

    void require(final String field) {
        required.add(field);
    }

    // A field whose marker a lookup checked was unique: kept when the fields not shown to work are left out
    void keepUnique(final String field) {
        unique.add(field);
    }

    // The markers held, but for those kept as unique
    Map<String, String> doubtedMarkers() {
        final Map<String, String> doubted = new HashMap<>(markers);
        unique.forEach(doubted::remove);
        return doubted;
    }

    // The field's example, or, if it has none or was sent it once, the field left out
    void exampleOrOut(final String field, final String example) {
        if (example == null || !moveTo(field, State.EXAMPLE, example)) {
            leaveOut(field);
        }
    }

    // The field left out, if it is sent and not required
    void leaveOut(final String field) {
        if (sends(field) && !required.contains(field)) {
            moveTo(field, State.LEFT_OUT, null);
        }
    }

    // The field left out as no row met the lookup of its marker, which it waits on if it turns out to be required
    void leaveOut(final String field, final Lookup lookup) {
        moveTo(field, State.LEFT_OUT, null);
        leftOutFor.put(field, lookup);
    }

    Optional<Lookup> lookupLeftOutFor(final String field) {
        return Optional.ofNullable(leftOutFor.get(field));
    }

    boolean isRequired(final String field) {
        return required.contains(field);
    }

    // Starts a try's changes afresh
    void startTry() {
        changedInTry.clear();
    }

    // The fields changed since the try started
    Set<String> changed() {
        return changedInTry;
    }

    boolean isIn(final String field, final State state) {
        return current.get(field) == state;
    }

    // The one field holding the value as its marker or its example; null if none or several do
    String fieldHolding(final String value) {
        final List<String> holding = markers.entrySet().stream().filter(marker -> marker.getValue().equals(value))
                .map(Map.Entry::getKey).collect(Collectors.toList());
        current.entrySet().stream().filter(field -> field.getValue() == State.EXAMPLE
                && value.equals(sending.get(field.getKey()))).forEach(field -> holding.add(field.getKey()));
        return holding.size() == 1 ? holding.get(0) : null;
    }

    // The values whose lookups a try's SQL is read for: each field's marker or example
    Collection<String> traced() {
        return current.entrySet().stream().filter(field -> field.getValue() == State.MARKER
                || field.getValue() == State.EXAMPLE).map(field -> sending.get(field.getKey()))
                .collect(Collectors.toList());
    }

    // Whether the field went to the state, sent the value, or left out for none; a state it was in once is skipped
    boolean moveTo(final String field, final State state, final String value) {
        if (!visited.computeIfAbsent(field, ignored -> EnumSet.noneOf(State.class)).add(state)) {
            return false;
        }
        markers.remove(field);
        current.put(field, state);
        changedInTry.add(field);
        if (value == null) {
            sending.remove(field);
        } else {
            sending.put(field, value);
        }
        return true;
    }

    // Leaves out every field that holds a marker, but those kept as unique
    void keepUniqueMarkers() {
        markers.keySet().stream().filter(field -> !unique.contains(field)).forEach(sending::remove);
        markers.keySet().retainAll(unique);
    }
}
