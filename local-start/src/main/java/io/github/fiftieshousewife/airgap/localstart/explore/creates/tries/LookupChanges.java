package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.SentBody.State;
import java.util.Optional;
import java.util.function.Function;

// What the lookups a try's SQL made of the values it sent change in the body. A marker looked up by a column a foreign
// key refers to gets the id of a row that meets the lookup; if none does, a required field needs a row for the lookup
// and any other is left out. A marker a lookup checked as unique is kept. An example no row met gets the id of a row
// that meets the lookup, or is narrowed down to the field it belongs to (see SharedExamples). A lookup of the
// logged-in user that no row met asks for a row holding the user's name (see Lookup#asUserRow)
final class LookupChanges {

    private final Function<Lookup, Optional<String>> rows;
    private final SentBody sent;
    private final SharedExamples examples;
    private String asking;

    LookupChanges(final Function<Lookup, Optional<String>> rows, final SentBody sent) {
        this.rows = rows;
        this.sent = sent;
        this.examples = new SharedExamples(rows);
    }

    // The field that last asked for a row sent the id of the row made for it, so no other field is
    void rowMade(final String id) {
        if (asking != null) {
            sent.moveTo(asking, State.ROW, id);
        }
    }

    // The lookup a required field needs a row for, if the lookup is of its marker and no row meets it
    Optional<Lookup> changes(final Lookup lookup) {
        if (lookup.isUser()) {
            asking = null;
            return lookup.isFound() ? Optional.empty() : Optional.of(lookup.asUserRow());
        }
        return fromLookup(lookup);
    }

    private Optional<Lookup> fromLookup(final Lookup lookup) {
        final String field = sent.fieldHolding(lookup.getValue());
        if (field == null || sent.states().isIn(field, State.EXAMPLE)) {
            fromExample(field, lookup);
            return Optional.empty();
        }
        return lookup.isFound() || sent.changed().contains(field) ? Optional.empty() : fromMarker(field, lookup);
    }

    private Optional<Lookup> fromMarker(final String field, final Lookup lookup) {
        if (lookup.isReferred()) {
            return referenced(field, lookup);
        }
        sent.held().keepUnique(field);
        return Optional.empty();
    }

    // An example no row met: the field sending it alone gets the id of a row that meets the lookup, if one does;
    // else the example is narrowed down to the field it belongs to
    private void fromExample(final String field, final Lookup lookup) {
        final Optional<String> row = field == null || lookup.isFound() ? Optional.empty() : rows.apply(lookup);
        if (row.isPresent()) {
            sent.moveTo(field, State.ROW, row.get());
        } else {
            examples.narrowed(lookup, sent);
        }
    }

    // A field whose marker was looked up as a row: the id of a row that meets the lookup's conditions, if one does
    Optional<Lookup> referenced(final String field, final Lookup lookup) {
        final Optional<String> row = rows.apply(lookup);
        if (row.isPresent()) {
            sent.moveTo(field, State.ROW, row.get());
        } else if (sent.states().isRequired(field)) {
            asking = field;
            return Optional.of(lookup);
        } else {
            sent.leaveOut(field, lookup);
        }
        return Optional.empty();
    }
}
