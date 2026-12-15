package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.SentBody.State;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lists.GrownLists;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lists.ListItems;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.missing.DocumentedPaths;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.missing.NullColumnFields;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A create's tries. The first sends each field its example or marker ({@link FirstBodies}); each later try changes what
 * the failure showed (a new marker for a clash, a row for a lookup that found none, the field's example, then the field
 * left out), else sends other documented values (OtherValues), the fields shown to work, then the required ones.
 */
public final class CreateTries {

    private final Map<String, Field> fields;
    private final SentBody sent;
    private final FailureChanges changes;
    private final GrownLists lists;
    private final LookupChanges lookups;
    private final FallBacks fallBacks;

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
        this.fallBacks = new FallBacks(sent, new OtherValues(sent, this.fields), this.fields);
    }

    /** @return the body of the next try */
    public Map<String, String> body() {
        final Map<String, String> body = new LinkedHashMap<>(sent.values());
        body.putAll(lists.items());
        return body;
    }

    /** @return the next body with only its required fields, as the document allows; empty if each field is */
    public Optional<Map<String, String>> requiredOnly() {
        final Map<String, String> body = body();
        final Map<String, String> required = new LinkedHashMap<>(body);
        required.keySet().removeIf(name -> !sent.states().isRequired(name.split("[.\\[]", 2)[0]));
        return required.size() == body.size() ? Optional.empty() : Optional.of(required);
    }

    /** @param sending a try's body @return where each value came from: its field's state, or a fresh row */
    public Map<String, String> sources(final Map<String, String> sending) {
        return sent.states().sources(sending, body());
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

    /** @param outcome what the last try showed @return what the create does next */
    public Next after(final TryOutcome outcome) {
        if (outcome.getStatus() / 100 == 2) {
            return Next.made(outcome.getMadeIn()).withNotTaken(changes.notTaken().stream()
                    .filter(field -> !body().containsKey(field.getField())).collect(Collectors.toList()));
        }
        sent.startTry();
        fallBacks.examplesIfBack(outcome.getText());
        outcome.getClashes().forEach(sent::fresh);
        outcome.getOverflows().forEach(this::plain);
        outcome.getTooLong().forEach(this::cut);
        final Optional<Lookup> needed = rowNeeded(listed(outcome));
        if (needed.isPresent()) {
            return Next.needsRow(needed.get());
        }
        return sent.changed().isEmpty() && !grown(outcome) ? fallBacks.after(outcome.getText(), this::body)
                : Next.send(body());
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
        Optional.ofNullable(sent.fieldHolding(value)).ifPresent(field -> sent.plain(field, "1"));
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

    // The outcome with each list sent as text named by its first item (see ListItems), and the fields writing the NOT
    // NULL columns its INSERT bound a NULL to (see NullColumnFields), each at its documented path (DocumentedPaths)
    private TryOutcome listed(final TryOutcome outcome) {
        final Map<String, String> missing = new LinkedHashMap<>(outcome.getMissing());
        final Map<String, String> types = new LinkedHashMap<>();
        fields.forEach((name, field) -> types.put(name, field.getType()));
        NullColumnFields.of(outcome.getNullColumns(), types, body().keySet()).forEach(missing::putIfAbsent);
        return outcome.toBuilder().missing(ListItems.of(DocumentedPaths.of(missing, fields.keySet()), sent::drop,
                fields::remove)).build();
    }

    // The lookup the create needs a row for: none after reaching another system, else a field's, else the failure's
    private Optional<Lookup> rowNeeded(final TryOutcome outcome) {
        lookups.failedWith(outcome);
        return GivenValues.switchedOff(outcome.getThrown(), fields, sent) ? Optional.empty()
                : Stream.concat(outcome.getLookups().stream().map(lookups::changes), outcome.getMisses().stream()
                .map(lookups::stricter)).filter(Optional::isPresent).map(Optional::get).findFirst()
                .map(Optional::of).orElseGet(() -> changes.fromText(outcome));
    }
}
