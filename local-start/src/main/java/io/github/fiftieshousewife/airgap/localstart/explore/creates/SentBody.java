package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// The body a create sends next: each field's value, the markers it still holds, the states each field has been in,
// so a field goes through each state once at most, and the fields the try being chosen changed
final class SentBody {

    enum State { MARKER, EXAMPLE, ROW, LEFT_OUT, MARKER_AGAIN, FRESH, FLIPPED, PLAIN, OFFERED, RUN_DATE, LATER_DATE }

    private final Map<String, String> sending;
    private final HeldMarkers markers = new HeldMarkers();
    private final FirstBody first;
    private final FieldStates fieldStates = new FieldStates();
    private final Set<String> changedInTry = new LinkedHashSet<>();

    SentBody(final FirstBody first) {
        this.sending = new LinkedHashMap<>(first.values());
        first.markers().forEach(markers::hold);
        fieldStates.start(first.markers().keySet(), State.MARKER);
        fieldStates.start(first.examples().keySet(), State.EXAMPLE);
        fieldStates.start(first.datedFields(), State.RUN_DATE);
        this.first = first;
    }

    FieldStates states() {
        return fieldStates;
    }

    HeldMarkers held() {
        return markers;
    }

    Map<String, String> values() {
        return new LinkedHashMap<>(sending);
    }

    boolean sends(final String field) {
        return sending.containsKey(field);
    }

    Optional<String> laterFor(final String field) {
        return first.later(sending.get(field));
    }

    // A plain value of the field's type (see FirstBody)
    Optional<String> plainFor(final String field) {
        return first.plain(field);
    }

    // The field left out, if it is sent and not required
    void leaveOut(final String field) {
        if (sends(field) && !fieldStates.isRequired(field)) {
            moveTo(field, State.LEFT_OUT, null);
        }
    }

    // The field left out as no row met the lookup of its marker, which it waits on if it turns out to be required
    void leaveOut(final String field, final Lookup lookup) {
        moveTo(field, State.LEFT_OUT, null);
        fieldStates.leftOutAfter(field, lookup);
    }

    // Whether the field was sent its first marker again, or a new one if it had none, as it's needed after all
    boolean markerAgain(final String field) {
        final String marker = first.markers().get(field);
        return marker == null ? first.fresh(field).map(made -> marked(field, State.FRESH, made)).orElse(false)
                : marked(field, State.MARKER_AGAIN, marker);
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

    void startTry() {
        changedInTry.clear();
    }

    Set<String> changed() {
        return changedInTry;
    }

    // The one field holding the value as its marker or its example; null if none or several do
    String fieldHolding(final String value) {
        final List<String> holding = markers.holding(value);
        fieldStates.in(EnumSet.of(State.EXAMPLE)).stream().filter(field -> value.equals(sending.get(field)))
                .forEach(holding::add);
        return holding.size() == 1 ? holding.get(0) : null;
    }

    // The values whose lookups a try's SQL is read for: each field's marker or example
    Collection<String> traced() {
        return fieldStates.in(EnumSet.complementOf(EnumSet.of(State.ROW, State.LEFT_OUT, State.RUN_DATE,
                State.LATER_DATE))).stream().map(sending::get)
                .filter(Objects::nonNull).collect(Collectors.toList());
    }

    // Whether the field went to the state, sent the value, or left out for none; a state it was in once is skipped
    boolean moveTo(final String field, final State state, final String value) {
        if (!fieldStates.enter(field, state)) {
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

    // Leaves the field out at once, whatever states it has been in
    void drop(final String field) {
        sending.remove(field);
        markers.release(field);
    }
}
