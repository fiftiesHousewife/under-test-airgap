package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

// The body a create sends next: each field's value, the markers it still holds, the states each field has been in,
// so a field goes through each state once at most, and the fields the try being chosen changed
final class SentBody {

    enum State { MARKER, EXAMPLE, ROW, LEFT_OUT }

    private final Map<String, String> sending;
    private final Map<String, String> markers = new HashMap<>();
    private final Map<String, Set<State>> visited = new HashMap<>();
    private final Map<String, State> current = new HashMap<>();
    private final Set<String> changedInTry = new LinkedHashSet<>();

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

    Map<String, String> heldMarkers() {
        return new HashMap<>(markers);
    }

    // The field holding the value as its marker, or null
    String fieldHolding(final String value) {
        return markers.entrySet().stream().filter(marker -> marker.getValue().equals(value)).map(Map.Entry::getKey)
                .findFirst().orElse(null);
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

    // Leaves out every field that holds a marker, but those kept
    void keepMarkersOf(final Set<String> kept) {
        markers.keySet().stream().filter(field -> !kept.contains(field)).forEach(sending::remove);
        markers.keySet().retainAll(kept);
    }
}
