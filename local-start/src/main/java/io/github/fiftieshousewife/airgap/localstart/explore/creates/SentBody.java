package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.Collection;
import java.util.EnumSet;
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

    enum State { MARKER, EXAMPLE, ROW, LEFT_OUT, MARKER_AGAIN, FRESH }

    private final Map<String, String> sending;
    private final HeldMarkers markers = new HeldMarkers();
    private final FirstBody first;
    private final FieldStates states = new FieldStates();
    private final Set<String> changedInTry = new LinkedHashSet<>();

    SentBody(final FirstBody first) {
        this.sending = new LinkedHashMap<>(first.values());
        first.markers().forEach(markers::hold);
        states.start(first.markers().keySet(), State.MARKER);
        states.start(first.examples().keySet(), State.EXAMPLE);
        this.first = first;
    }

    Map<String, String> values() {
        return new LinkedHashMap<>(sending);
    }

    boolean sends(final String field) {
        return sending.containsKey(field);
    }

    void require(final String field) {
        states.require(field);
    }

    // A field whose marker a lookup checked was unique: kept when the fields not shown to work are left out
    void keepUnique(final String field) {
        markers.keepUnique(field);
    }

    Map<String, String> doubtedMarkers() {
        return markers.doubted();
    }

    // The field's example, or, if it has none or was sent it once, the field left out
    void exampleOrOut(final String field, final String example) {
        if (example == null || !moveTo(field, State.EXAMPLE, example)) {
            leaveOut(field);
        }
    }

    // The field left out, if it is sent and not required
    void leaveOut(final String field) {
        if (sends(field) && !states.isRequired(field)) {
            moveTo(field, State.LEFT_OUT, null);
        }
    }

    // The field left out as no row met the lookup of its marker, which it waits on if it turns out to be required
    void leaveOut(final String field, final Lookup lookup) {
        moveTo(field, State.LEFT_OUT, null);
        states.leftOutAfter(field, lookup);
    }

    Optional<Lookup> lookupLeftOutFor(final String field) {
        return states.lookupLeftOutFor(field);
    }

    // The field's first marker sent again, as a failure says it is needed after it was left out; whether it was
    boolean markerAgain(final String field) {
        final String marker = first.markers().get(field);
        return marker != null && marked(field, State.MARKER_AGAIN, marker);
    }

    // A new marker for the field holding the value, as an INSERT of it broke a unique key
    void fresh(final String value) {
        final String field = fieldHolding(value);
        if (field != null) {
            first.fresh(field).ifPresent(marker -> marked(field, State.FRESH, marker));
        }
    }

    private boolean marked(final String field, final State state, final String marker) {
        final boolean sent = moveTo(field, state, marker);
        if (sent) {
            markers.hold(field, marker);
        }
        return sent;
    }

    boolean isRequired(final String field) {
        return states.isRequired(field);
    }

    void startTry() {
        changedInTry.clear();
    }

    Set<String> changed() {
        return changedInTry;
    }

    boolean isIn(final String field, final State state) {
        return states.isIn(field, state);
    }

    // The one field holding the value as its marker or its example; null if none or several do
    String fieldHolding(final String value) {
        final List<String> holding = markers.holding(value);
        states.in(EnumSet.of(State.EXAMPLE)).stream().filter(field -> value.equals(sending.get(field)))
                .forEach(holding::add);
        return holding.size() == 1 ? holding.get(0) : null;
    }

    // The values whose lookups a try's SQL is read for: each field's marker or example
    Collection<String> traced() {
        return states.in(EnumSet.complementOf(EnumSet.of(State.ROW, State.LEFT_OUT))).stream().map(sending::get)
                .collect(Collectors.toList());
    }

    // Whether the field went to the state, sent the value, or left out for none; a state it was in once is skipped
    boolean moveTo(final String field, final State state, final String value) {
        if (!states.enter(field, state)) {
            return false;
        }
        markers.release(field);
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
        markers.releaseDoubted().forEach(sending::remove);
    }
}
