package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.SentBody.State;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

// A lookup that found no row, by a column a foreign key refers to, of an example rather than a marker: the example
// can't be tied to one field, as others may send it too, and a row keyed by it could clash. The first field sending
// it that hasn't yet been sent its marker again gets it, the others keeping the example, so the next try's SQL shows
// whether the lookup followed that field; if not, the next field gets its marker on the next miss. A lookup whose key
// a row already holds missed only by its other conditions, as a check for an office's holidays finds none, and
// changes nothing. A plain number several fields were sent, as their code parses each, is narrowed the same way with a
// number marker
final class SharedExamples {

    private final Function<Lookup, Optional<String>> rows;

    SharedExamples(final Function<Lookup, Optional<String>> rows) {
        this.rows = rows;
    }

    // Whether a field was sent its marker
    boolean narrowed(final Lookup lookup, final SentBody sent) {
        if (lookup.isFound() || !lookup.isReferred() || rows.apply(byKeyOnly(lookup)).isPresent()) {
            return false;
        }
        return sent.values().entrySet().stream().filter(each -> each.getValue().equals(lookup.getValue()))
                .map(Map.Entry::getKey).filter(field -> sent.states().isIn(field, State.EXAMPLE)
                        || sent.states().isIn(field, State.PLAIN)).sorted().anyMatch(field -> again(field, sent));
    }

    // A plain number's field gets a number marker, as its code parses it; an example's its marker
    private static boolean again(final String field, final SentBody sent) {
        return sent.states().isIn(field, State.PLAIN) ? sent.firstBody().freshNumber(field)
                .map(made -> sent.marked(field, State.NUMBER, made)).orElse(false) : sent.markerAgain(field);
    }

    // The lookup with only its column compared with its value, so a row holding the key meets it
    private static Lookup byKeyOnly(final Lookup lookup) {
        return Lookup.builder().table(lookup.getTable()).column(lookup.getColumn()).value(lookup.getValue())
                .referred(true).conditions(RowConditions.builder().table(lookup.getTable())
                        .lookedUpBy(lookup.getColumn())
                        .own(Collections.singletonMap(lookup.getColumn(), lookup.getValue())).build()).build();
    }
}
