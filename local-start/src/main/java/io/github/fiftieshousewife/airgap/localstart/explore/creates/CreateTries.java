package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.SentBody.State;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * A create's tries. The first sends each field its marker (see {@link FirstBody}); each later try changes what the
 * failure before showed. A marker looked up by a column a foreign key refers to gets the id of a row of that table,
 * or the field waits on the table if it is required, or is left out. A marker the failure quotes, or a field it
 * mentions, gets the API document's example, then is left out; a field it mentions that wasn't sent is added with
 * its example, and is required from then on. A failure that changes nothing sends only the fields shown to work,
 * once. Each field goes through each of its states once at most, so the tries end.
 */
public final class CreateTries {

    private final Map<String, Field> fields;
    private final Function<Lookup, Optional<String>> rows;
    private final SentBody sent;
    private final Set<String> required = new HashSet<>();
    private final Set<String> unique = new HashSet<>();
    private final Set<String> changed = new LinkedHashSet<>();
    private boolean fellBack;

    /**
     * @param fields the create's fields, by name
     * @param rows the id of a row that meets a lookup's conditions, if there is one
     * @param first the first try
     */
    public CreateTries(final Map<String, Field> fields, final Function<Lookup, Optional<String>> rows,
            final FirstBody first) {
        this.fields = new LinkedHashMap<>(fields);
        this.rows = rows;
        this.sent = new SentBody(first);
        fields.values().stream().filter(Field::isRequired).map(Field::getName).forEach(required::add);
    }

    /** @return the body of the next try */
    public Map<String, String> body() {
        return sent.values();
    }

    /** @return the markers the next try sends */
    public Collection<String> markers() {
        return sent.heldMarkers().values();
    }

    /**
     * @param outcome what the last try showed
     * @return what the create does next
     */
    public Next after(final TryOutcome outcome) {
        if (outcome.getStatus() / 100 == 2) {
            return Next.made(outcome.getMadeIn());
        }
        changed.clear();
        for (final Lookup lookup : outcome.getLookups()) {
            final Optional<Lookup> waiting = fromLookup(lookup);
            if (waiting.isPresent()) {
                return Next.waitOn(waiting.get());
            }
        }
        fromText(outcome.getText());
        return changed.isEmpty() ? fallBackOrStop(outcome.getText()) : Next.send(body());
    }

    // The lookup a required field waits on, if it is of a marker no row meets the conditions of
    private Optional<Lookup> fromLookup(final Lookup lookup) {
        final String field = sent.fieldHolding(lookup.getValue());
        if (field == null || lookup.isFound() || changed.contains(field)) {
            return Optional.empty();
        } else if (!lookup.isReferred()) {
            unique.add(field);
            return Optional.empty();
        }
        return referenced(field, lookup);
    }

    // A field whose marker was looked up as a row: the id of a row that meets the lookup's conditions, if one does
    private Optional<Lookup> referenced(final String field, final Lookup lookup) {
        final Optional<String> row = rows.apply(lookup);
        if (row.isPresent()) {
            moveTo(field, State.ROW, row.get());
        } else if (required.contains(field)) {
            return Optional.of(lookup);
        } else {
            moveTo(field, State.LEFT_OUT, null);
        }
        return Optional.empty();
    }

    private void fromText(final String text) {
        final Map<String, String> held = sent.heldMarkers();
        unique.forEach(held::remove);
        final Set<String> named = FailureText.quoting(text, held);
        named.addAll(FailureText.mentioned(text, fields.keySet()));
        named.removeAll(changed);
        named.forEach(this::fromMention);
    }

    // A field the failure points at: added with its example if it wasn't sent, else its example, else left out
    private void fromMention(final String field) {
        if (!sent.sends(field)) {
            required.add(field);
        }
        final String example = fields.get(field).getExample();
        if (example == null || !moveTo(field, State.EXAMPLE, example)) {
            leaveOut(field);
        }
    }

    private void leaveOut(final String field) {
        if (sent.sends(field) && !required.contains(field)) {
            moveTo(field, State.LEFT_OUT, null);
        }
    }

    private boolean moveTo(final String field, final State state, final String value) {
        final boolean moved = sent.moveTo(field, state, value);
        if (moved) {
            changed.add(field);
        }
        return moved;
    }

    // After a failure that changed nothing: once, only the fields shown to work, then the failure ends the tries
    private Next fallBackOrStop(final String failure) {
        if (fellBack) {
            return Next.stopped(failure);
        }
        fellBack = true;
        sent.keepMarkersOf(unique);
        return Next.send(body());
    }
}
