package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.SentBody.State;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * A create's tries. The first sends each field its example or its marker (see {@link FirstBodies}); each later try
 * changes what the failure before showed. A value an INSERT bound that broke a unique key gets a new marker; one looked
 * up by a column a foreign key refers to, a row meeting the lookup, a wait if required, or is left out. A field the
 * failure is about, or whose marker it quotes, gets its example, then is left out; one it names that isn't sent is
 * added. A failure changing nothing sends the fields shown to work, once. Each field enters each state once at most.
 */
public final class CreateTries {

    private final Map<String, Field> fields;
    private final Function<Lookup, Optional<String>> rows;
    private final SentBody sent;
    private Lookup waitingOn;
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
        fields.values().stream().filter(Field::isRequired).map(Field::getName).forEach(sent::require);
    }

    /** @return the body of the next try */
    public Map<String, String> body() {
        return sent.values();
    }

    /** @return the values whose lookups the next try's SQL is read for: each field's marker or example */
    public Collection<String> traced() {
        return sent.traced();
    }

    /**
     * @param outcome what the last try showed
     * @return what the create does next
     */
    public Next after(final TryOutcome outcome) {
        if (outcome.getStatus() / 100 == 2) {
            return Next.made(outcome.getMadeIn());
        }
        sent.startTry();
        outcome.getClashes().forEach(sent::fresh);
        for (final Lookup lookup : outcome.getLookups()) {
            final Optional<Lookup> waiting = fromLookup(lookup);
            if (waiting.isPresent()) {
                return Next.waitOn(waiting.get());
            }
        }
        fromText(outcome.getText());
        return afterText(outcome.getText());
    }

    private Next afterText(final String text) {
        if (waitingOn != null) {
            final Lookup lookup = waitingOn;
            waitingOn = null;
            return Next.waitOn(lookup);
        }
        return sent.changed().isEmpty() ? fallBackOrStop(text) : Next.send(body());
    }

    // The lookup a required field waits on, if it is of a marker no row meets the conditions of
    private Optional<Lookup> fromLookup(final Lookup lookup) {
        final String field = sent.fieldHolding(lookup.getValue());
        if (field == null || lookup.isFound() || sent.changed().contains(field)) {
            return Optional.empty();
        } else if (!lookup.isReferred()) {
            sent.held().keepUnique(field);
            return Optional.empty();
        }
        return referenced(field, lookup);
    }

    // A field whose marker was looked up as a row: the id of a row that meets the lookup's conditions, if one does
    private Optional<Lookup> referenced(final String field, final Lookup lookup) {
        final Optional<String> row = rows.apply(lookup);
        if (row.isPresent()) {
            sent.moveTo(field, State.ROW, row.get());
        } else if (sent.isRequired(field)) {
            return Optional.of(lookup);
        } else {
            sent.leaveOut(field, lookup);
        }
        return Optional.empty();
    }

    private void fromText(final String text) {
        final Set<String> quoted = FailureText.quoting(text, sent.held().doubted());
        final Set<String> subjects = FailureText.subjects(text, fields.keySet());
        quoted.removeAll(sent.changed());
        subjects.removeAll(sent.changed());
        subjects.removeAll(quoted);
        quoted.forEach(field -> sent.exampleOrOut(field, fields.get(field).getExample()));
        subjects.forEach(this::fromSubject);
        FailureText.named(text, fields.keySet()).stream().filter(field -> !sent.sends(field)
                && !sent.changed().contains(field)).forEach(this::added);
    }

    // A field a sentence of the failure is about: added if it wasn't sent, as a required field; its example if it
    // holds its marker; left out if it holds its example. A field holding a row's id or the run's date is kept.
    private void fromSubject(final String field) {
        if (!sent.sends(field)) {
            added(field);
        } else if (sent.isIn(field, State.MARKER)) {
            sent.exampleOrOut(field, fields.get(field).getExample());
        } else if (sent.isIn(field, State.EXAMPLE)) {
            sent.leaveOut(field);
        }
    }

    // A required field not sent: a row for the lookup it was left out after, else its example, else its marker again
    private void added(final String field) {
        sent.require(field);
        final Optional<Lookup> lookup = sent.lookupLeftOutFor(field);
        if (lookup.isPresent()) {
            waitingOn = referenced(field, lookup.get()).orElse(null);
        } else {
            final String example = fields.get(field).getExample();
            if (example == null || !sent.moveTo(field, State.EXAMPLE, example)) {
                sent.markerAgain(field);
            }
        }
    }

    // After a failure that changed nothing: once, only the fields shown to work, then the failure ends the tries
    private Next fallBackOrStop(final String failure) {
        if (fellBack) {
            return Next.stopped(failure);
        }
        fellBack = true;
        sent.keepUniqueMarkers();
        return Next.send(body());
    }
}
