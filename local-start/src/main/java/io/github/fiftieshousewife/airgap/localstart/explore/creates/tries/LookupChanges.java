package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.NoneFound;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.SentBody.State;
import java.util.Optional;
import java.util.function.Function;

// What the lookups a try's SQL made of the values it sent change in the body. A marker looked up by a column a foreign
// key refers to gets the id of a row that meets the lookup; if none does, a required field needs a row for the lookup
// and any other is left out. A marker looked up by another column, that the failure says found nothing for the field
// or quotes the marker of (see NoneFound), sends a value a row holds there, else needs a row holding the marker, as a
// reset is found by its key; else the lookup checked it as unique, and it is kept. An example no row met gets the id
// of a row that meets the lookup, or is narrowed down to the field it belongs to (see SharedExamples), or else, a row
// holding it by its key alone, a required field asks for a row that meets the stricter lookup. A lookup of the
// logged-in user that no row met asks for a row holding the user's name (see Lookup#holdingItsValue). A row sent that
// fails a stricter lookup of its id is replaced (see ChosenRows)
final class LookupChanges {

    private final Function<Lookup, Optional<String>> rows;
    private final SentBody sent;
    private final SharedExamples examples;
    private final ChosenRows chosen = new ChosenRows();
    private String asking;
    private Lookup askingFor;
    private String failure = "";

    LookupChanges(final Function<Lookup, Optional<String>> rows, final SentBody sent) {
        this.rows = rows;
        this.sent = sent;
        this.examples = new SharedExamples(rows);
    }

    // The field that last asked for a row sent the id of the row made for it, so no other field is
    void rowMade(final String id) {
        if (asking != null) {
            toRow(asking, id, askingFor);
        }
    }

    // A row the field was sent that failed a stricter lookup of its id: a row that meets that lookup, else one asked
    // for once if the field is required (see ChosenRows)
    Optional<Lookup> stricter(final Lookup missed) {
        final Optional<String> field = chosen.replacing(missed, sent);
        final Optional<String> row = field.flatMap(ignored -> rows.apply(missed))
                .filter(id -> !id.equals(missed.getValue()));
        if (row.isPresent()) {
            sent.states().reopen(field.get(), State.ROW);
            toRow(field.get(), row.get(), missed);
        } else if (field.isPresent() && sent.states().isRequired(field.get()) && chosen.firstAsk(field.get(), missed)) {
            sent.states().reopen(field.get(), State.ROW);
            ask(field.get(), missed);
            return Optional.of(missed);
        }
        return Optional.empty();
    }

    private void toRow(final String field, final String id, final Lookup lookup) {
        if (sent.moveTo(field, State.ROW, id)) {
            chosen.chose(field, lookup);
        }
    }

    private void ask(final String field, final Lookup lookup) {
        asking = field;
        askingFor = lookup;
    }

    // The text of the failure the lookups came before
    void failedWith(final String text) {
        failure = text == null ? "" : text;
    }

    // The lookup a required field needs a row for, if the lookup is of its marker and no row meets it
    Optional<Lookup> changes(final Lookup lookup) {
        if (lookup.isUser()) {
            asking = null;
            return lookup.isFound() ? Optional.empty() : Optional.of(lookup.holdingItsValue());
        }
        return fromLookup(lookup);
    }

    private Optional<Lookup> fromLookup(final Lookup lookup) {
        final String field = sent.fieldHolding(lookup.getValue());
        if (field == null || sent.states().isIn(field, State.EXAMPLE)) {
            return fromExample(field, lookup);
        }
        return lookup.isFound() || sent.changed().contains(field) ? Optional.empty() : fromMarker(field, lookup);
    }

    private Optional<Lookup> fromMarker(final String field, final Lookup lookup) {
        if (lookup.isReferred()) {
            return referenced(field, lookup);
        }
        if (NoneFound.isSaidOf(failure, field) || NoneFound.isSaidOfValue(failure, lookup.getValue())) {
            return foundBy(field, lookup);
        }
        sent.held().keepUnique(field);
        return Optional.empty();
    }

    // A field a row is found by: a value a row holds, such as a key the application wrote; else a row made holding
    // the marker
    private Optional<Lookup> foundBy(final String field, final Lookup lookup) {
        final Optional<String> held = rows.apply(lookup);
        if (held.isPresent()) {
            toRow(field, held.get(), lookup);
            return Optional.empty();
        }
        ask(field, lookup);
        return Optional.of(lookup.holdingItsValue());
    }

    // An example no row met: the field sending it alone gets the id of a row that meets the lookup, if one does; else
    // the example is narrowed down to the field it belongs to; else, a row holding the example by its key alone, a
    // required field asks for a row that meets the lookup's other conditions too
    private Optional<Lookup> fromExample(final String field, final Lookup lookup) {
        if (field == null || lookup.isFound()) {
            examples.narrowed(lookup, sent);
            return Optional.empty();
        }
        final Optional<String> row = rows.apply(lookup);
        if (row.isPresent()) {
            toRow(field, row.get(), lookup);
            return Optional.empty();
        }
        return examples.narrowed(lookup, sent) ? Optional.empty() : stricterThanItsKey(field, lookup);
    }

    private Optional<Lookup> stricterThanItsKey(final String field, final Lookup lookup) {
        if (!lookup.isStricterThanItsKey() || !sent.states().isRequired(field)) {
            return Optional.empty();
        }
        ask(field, lookup);
        return Optional.of(lookup);
    }

    // A field whose marker was looked up as a row: the id of a row that meets the lookup's conditions, if one does
    Optional<Lookup> referenced(final String field, final Lookup lookup) {
        final Optional<String> row = rows.apply(lookup);
        if (row.isPresent()) {
            toRow(field, row.get(), lookup);
        } else if (sent.states().isRequired(field)) {
            ask(field, lookup);
            return Optional.of(lookup);
        } else {
            sent.leaveOut(field, lookup);
        }
        return Optional.empty();
    }
}
