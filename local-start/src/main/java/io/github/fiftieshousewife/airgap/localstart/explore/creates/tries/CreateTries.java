package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.SentBody.State;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lists.GrownLists;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A create's tries. The first sends each field its example or its marker ({@link FirstBodies}); each later try changes
 * what the failure before showed: a new marker for a value that broke a unique key, a row for a lookup that found none
 * (LookupChanges), the example for a field the failure is about, then the field left out. A failure changing nothing
 * sends other documented values (OtherValues), the fields shown to work (ReturnedFailure), then the required ones.
 */
public final class CreateTries {

    private final Map<String, Field> fields;
    private final SentBody sent;
    private final FailureChanges changes;
    private final GrownLists lists;
    private final ReturnedFailure returned = new ReturnedFailure();
    private final LookupChanges lookups;
    private final OtherValues others;
    private int fallBacks;

    /**
     * @param fields the create's fields, by name
     * @param rows the id of a row that meets a lookup's conditions, if there is one
     * @param first the first try
     */
    public CreateTries(final Map<String, Field> fields, final Function<Lookup, Optional<String>> rows,
            final FirstBody first) {
        this.fields = new LinkedHashMap<>(fields);
        this.sent = new SentBody(first);
        this.lookups = new LookupChanges(rows, sent);
        fields.values().stream().filter(Field::isRequired).map(Field::getName).forEach(sent.states()::require);
        this.changes = new FailureChanges(this.fields, sent, lookups::referenced);
        this.lists = new GrownLists(this.fields.keySet(), name -> this.fields.get(name).getType());
        this.others = new OtherValues(sent, this.fields);
    }

    /** @return the body of the next try */
    public Map<String, String> body() {
        final Map<String, String> body = new LinkedHashMap<>(sent.values());
        body.putAll(lists.items());
        return body;
    }

    /** @return the last part of each field's name, as the application's code reads it */
    public Set<String> lastParts() {
        return fields.keySet().stream().map(name -> name.substring(name.lastIndexOf('.') + 1))
                .collect(Collectors.toCollection(LinkedHashSet::new));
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
            return Next.made(outcome.getMadeIn()).withNotTaken(changes.notTaken().stream()
                    .filter(field -> !body().containsKey(field.getField())).collect(Collectors.toList()));
        }
        sent.startTry();
        returned.examplesIfBack(outcome.getText(), sent, fields);
        outcome.getClashes().forEach(sent::fresh);
        outcome.getOverflows().forEach(this::plain);
        outcome.getTooLong().forEach(this::cut);
        final Optional<Lookup> needed = rowNeeded(outcome);
        if (needed.isPresent()) {
            return Next.needsRow(needed.get());
        }
        return sent.changed().isEmpty() && !grown(outcome) ? fallBackOrStop(outcome.getText()) : Next.send(body());
    }

    /** @return the last body, each marker and each value given that broke a unique key fresh, to make another row */
    public Map<String, String> again(final Collection<String> clashing) {
        return sent.firstBody().freshFor(body(), sent.held(), clashing);
    }

    /**
     * @param id the id of the row made with SQL for the lookup the last try asked a row for
     * @return the next try, the field that asked sending that id
     */
    public Next rowMade(final String id) {
        lookups.rowMade(id);
        return Next.send(body());
    }

    // The field holding a number out of its column's range sent 1, as a marker is too long for a short number
    private void plain(final String value) {
        Optional.ofNullable(sent.fieldHolding(value)).ifPresent(field -> sent.moveTo(field, State.PLAIN, "1"));
    }

    // The field holding a value longer than its column holds sent it cut to the column's size, held as its marker
    private void cut(final String value, final int size) {
        Optional.ofNullable(sent.fieldHolding(value))
                .ifPresent(field -> sent.marked(field, State.OFFERED, UniqueValueMarkers.cut(value, size)));
    }

    private boolean grown(final TryOutcome outcome) {
        lists.take(outcome.getCodeValues());
        return lists.grow(outcome.getThrown() == null ? outcome.getText()
                : outcome.getText() + "\n" + outcome.getThrown(), sent.values());
    }

    // The lookup the create needs a row for: none after reaching another system, else a field's, else the failure's
    private Optional<Lookup> rowNeeded(final TryOutcome outcome) {
        lookups.failedWith(outcome);
        return GivenValues.switchedOff(outcome.getThrown(), fields, sent) ? Optional.empty()
                : Stream.concat(outcome.getLookups().stream().map(lookups::changes), outcome.getMisses().stream()
                .map(lookups::stricter)).filter(Optional::isPresent).map(Optional::get).findFirst()
                .map(Optional::of).orElseGet(() -> changes.fromText(outcome));
    }

    // After a failure changing nothing: other values (OtherValues), the fields shown to work, the required ones, a stop
    private Next fallBackOrStop(final String failure) {
        if (others.next(failure) || shownToWork(failure)) {
            return Next.send(body());
        }
        final List<String> optional = body().keySet().stream().filter(field -> !sent.states().isRequired(field))
                .collect(Collectors.toList());
        if (fallBacks > 2 || optional.isEmpty()) {
            return Next.stopped(failure);
        }
        optional.forEach(sent::drop);
        return Next.send(body());
    }

    // The first fallback, unless leaving out the markers the tries didn't confirm leaves the body as it was
    private boolean shownToWork(final String failure) {
        fallBacks++;
        final boolean changed = fallBacks == 1 && returned.fellBack(failure, sent);
        fallBacks = changed ? fallBacks : Math.max(fallBacks, 2);
        return changed;
    }
}
