package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.NoneFound;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.SentBody.State;
import java.util.Optional;
import java.util.function.Function;

// What the lookups of the values a try sent change in the body. A marker looked up by a column a foreign key refers to
// gets a row's id, else a required field asks for a row and another is left out. One a failure says found nothing (see
// NoneFound), or before a server error, gets a row's value or asks for a row; else it was checked as free and is kept,
// as is an example checked so by a unique column. Another example no row met gets a row's id, is narrowed to its field
// (see SharedExamples) or asks for a stricter row; the user's lookup, and a join table's lookup relating two ids sent,
// a row holding the value, changing no field; see also ChosenRows. A row's key is one no other field sends, so a later
// lookup by it shows the one field it followed; an optional field with no such row, as small keys are often sent by
// other fields, gets any row meeting the lookup rather than being left out
final class LookupChanges {

    private final Function<Lookup, Optional<String>> rows;
    private final SentBody sent;
    private final SharedExamples examples;
    private final ChosenRows chosen = new ChosenRows();
    private String asking;
    private Lookup askingFor;
    private String failure = "";
    private Lookup lastBeforeError;

    LookupChanges(final Function<Lookup, Optional<String>> rows, final SentBody sent) {
        this.rows = rows;
        this.sent = sent;
        this.examples = new SharedExamples(rows);
    }

    // The field that last asked for a row sent the id of the row made for it, so no other field is
    void rowMade(final String id) {
        Optional.ofNullable(asking).ifPresent(field -> toRow(field, id, askingFor));
    }

    // A row sent that failed a stricter lookup of its id: one meeting it, else one asked once if required (ChosenRows)
    Optional<Lookup> stricter(final Lookup missed) {
        final Optional<String> field = chosen.replacing(missed, sent);
        final Optional<String> row = field.flatMap(each -> rows.apply(missed.avoiding(each, sent.values())))
                .filter(id -> !id.equals(missed.getValue()));
        if (row.isPresent()) {
            sent.states().reopen(field.get(), State.ROW);
            toRow(field.get(), row.get(), missed);
        } else if (field.isPresent() && sent.states().isRequired(field.get()) && chosen.firstAsk(field.get(), missed)) {
            sent.states().reopen(field.get(), State.ROW);
            return Optional.of(ask(field.get(), missed));
        }
        return Optional.empty();
    }

    private boolean sentARow(final String field, final Lookup lookup) {
        return sentRow(field, rows.apply(lookup.avoiding(field, sent.values())), lookup);
    }

    private boolean sentRow(final String field, final Optional<String> row, final Lookup lookup) {
        row.ifPresent(id -> toRow(field, id, lookup));
        return row.isPresent();
    }

    private void toRow(final String field, final String id, final Lookup lookup) {
        if (sent.moveTo(field, State.ROW, id)) {
            chosen.chose(field, lookup);
        }
    }

    // The lookup the field asks a row for, its row to hold none of the values the body's other fields send
    private Lookup ask(final String field, final Lookup lookup) {
        asking = field;
        askingFor = lookup.avoiding(field, sent.values());
        return askingFor;
    }

    void failedWith(final TryOutcome outcome) {
        failure = outcome.getText() == null ? "" : outcome.getText();
        lastBeforeError = outcome.lastLookupBeforeServerError();
    }

    // The lookup a required field needs a row for, if the lookup is of its marker and no row meets it
    Optional<Lookup> changes(final Lookup lookup) {
        if (lookup.isUser() || lookup.isRelating()) {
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
        if (isNeeded(field, lookup)) {
            return foundBy(field, lookup);
        }
        sent.held().keepUnique(field);
        return Optional.empty();
    }

    private boolean isKept(final String field, final Lookup lookup) {
        return field == null || lookup.isFound() || lookup.isFreeCheck() && !isNeeded(field, lookup);
    }

    // Whether a lookup looked for a row the create needs: the failure says it found none, or a server error followed
    private boolean isNeeded(final String field, final Lookup lookup) {
        return lookup.equals(lastBeforeError) || NoneFound.isSaidOf(failure, field, lookup.getValue());
    }

    // A field a row is found by: a value a row holds, such as a key the application wrote; else a row made holding it
    private Optional<Lookup> foundBy(final String field, final Lookup lookup) {
        return sentARow(field, lookup) ? Optional.empty() : Optional.of(ask(field, lookup).holdingItsValue());
    }

    // An example no row met, unless checked as free: a row's id, else narrowed to its field, else a row asked for
    private Optional<Lookup> fromExample(final String field, final Lookup lookup) {
        if (isKept(field, lookup)) {
            examples.narrowed(lookup, sent);
            return Optional.empty();
        }
        return sentARow(field, lookup) || examples.narrowed(lookup, sent) ? Optional.empty()
                : stricterThanItsKey(field, lookup);
    }

    private Optional<Lookup> stricterThanItsKey(final String field, final Lookup lookup) {
        return lookup.isStricterThanItsKey() && sent.states().isRequired(field) ? Optional.of(ask(field, lookup))
                : Optional.empty();
    }

    // A field whose marker was looked up as a row: the id of a row that meets the lookup's conditions, if one does
    Optional<Lookup> referenced(final String field, final Lookup lookup) {
        if (sentARow(field, lookup)) {
            return Optional.empty();
        }
        if (sent.states().isRequired(field)) {
            return Optional.of(ask(field, lookup));
        }
        if (!sentRow(field, rows.apply(lookup), lookup)) {
            sent.leaveOut(field, lookup);
        }
        return Optional.empty();
    }
}
