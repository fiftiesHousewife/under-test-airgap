package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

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

// The body a create sends next: each field's value and markers, the states it went through, the fields a try changed
final class SentBody {

    enum State { MARKER, EXAMPLE, ROW, LEFT_OUT, MARKER_AGAIN, FRESH, FLIPPED, PLAIN, OFFERED, OTHER, RUN_DATE,
        LATER_DATE, NUMBER }

    private final Map<String, String> sending;
    private final HeldMarkers markers = new HeldMarkers();
    private final FirstBody first;
    private final FieldStates fieldStates = new FieldStates();
    private final Set<String> changedInTry = new LinkedHashSet<>();
    private final Map<String, String> dropped = new LinkedHashMap<>();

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

    FirstBody firstBody() {
        return first;
    }
    // The field left out if sent and not required; a value that replaced its marker is kept to send again (restored)
    void leaveOut(final String field) {
        final Optional<String> corrected = Optional.ofNullable(sending.get(field)).filter(ignored -> first.markers()
                .containsKey(field) && !markers.unconfirmed().containsKey(field));
        if (sends(field) && !fieldStates.isRequired(field) && moveTo(field, State.LEFT_OUT, null)) {
            corrected.ifPresent(value -> dropped.put(field, value));
        }
    }

    // The field left out as no row met its marker's lookup; it asks for a row of that table if it turns out required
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
        Optional.ofNullable(fieldHolding(value))
                .ifPresent(field -> first.fresh(field).ifPresent(marker -> marked(field, State.FRESH, marker)));
    }

    boolean marked(final String field, final State state, final String marker) {
        final boolean sent = moveTo(field, state, marker);
        if (sent && marker.equals(sending.get(field))) {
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
                State.LATER_DATE))).stream().map(sending::get).filter(Objects::nonNull).collect(Collectors.toList());
    }

    // Whether the field went to the state, sent the value fitted to those it allows (see AllowedValues), or left out
    // for none; a state it was in once is skipped, as is a value the field allows nothing in place of
    boolean moveTo(final String field, final State state, final String value) {
        final Optional<String> fitted = value == null ? Optional.empty() : first.allowedOf(field).fitted(value);
        if (value != null && !fitted.isPresent() || !fieldStates.enter(field, state)) {
            return false;
        }
        markers.release(field);
        changedInTry.add(field);
        sending.remove(field);
        fitted.ifPresent(fit -> sending.put(field, fit));
        return true;
    }

    // Leaves out each field holding a marker, but those unique or required, kept to send again (see restored)
    void keepUniqueMarkers() {
        markers.releaseUnconfirmed(fieldStates::isRequired).forEach(this::drop);
    }

    // Leaves the field out at once, whatever states it has been in, keeping the value it held; whether it was sent
    boolean drop(final String field) {
        final Optional<String> held = Optional.ofNullable(sending.remove(field));
        held.ifPresent(value -> dropped.put(field, value));
        markers.keep(field);
        return held.isPresent();
    }

    // Whether the field was sent again the value it held when dropped, as leaving it out showed it was not the fault
    boolean restored(final String field) {
        final String value = dropped.remove(field);
        if (value != null) {
            sending.put(field, value);
            changedInTry.add(field);
            markers.holdAgain(field);
        }
        return value != null;
    }
}
