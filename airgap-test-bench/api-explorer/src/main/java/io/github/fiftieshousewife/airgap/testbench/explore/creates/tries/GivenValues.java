package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.ColumnFits;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.GivenDates;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.OtherSystems;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.PatternDates;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.SentBody.State;
import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.SentValue;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.ValueSource;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// The values a failure gives fields: the values offered a field, the first of them once; the plain value of the type
// the model holds for a field a message typed (see TriedRules); a date in the range it states or on the side of the
// run's date it asks for (see GivenDates); the run's date written in a date pattern another field sent that it quotes
// (see PatternDates), a guess, so only to a field nothing else changed; and a value that fits the column the database
// said a field's value was too long for (see ColumnFits). What a message lists, the value a rule expected, the most
// characters a field takes and the type it shows are rules of the create's model (see TriedRules)
final class GivenValues {

    private final Map<String, Field> fields;
    private final SentBody sent;

    GivenValues(final Map<String, Field> fields, final SentBody sent) {
        this.fields = fields;
        this.sent = sent;
    }

    // Whether the request failed reaching another system (see OtherSystems): then each true-or-false field sent true is
    // sent false, as one of them switched the request onto that path
    static boolean switchedOff(final String thrown, final Map<String, Field> fields, final SentBody sent) {
        if (!OtherSystems.reached(thrown)) {
            return false;
        }
        sent.values().entrySet().stream().filter(entry -> "true".equals(entry.getValue()))
                .map(Map.Entry::getKey).filter(field -> "boolean".equals(fields.get(field).getType()))
                .collect(Collectors.toList())
                .forEach(field -> sent.moveTo(field, State.FLIPPED, SentValue.of("false", ValueSource.FLIPPED)));
        return true;
    }

    // The field holding a number out of its column's range sent 1, as a marker is too long for a short number; the
    // field holding a value longer than its column holds sent it cut to the column's size, held as its marker
    static void fromColumns(final TryOutcome outcome, final SentBody sent) {
        outcome.getOverflows().forEach(value -> Optional.ofNullable(sent.fieldHolding(value))
                .ifPresent(field -> plain(sent, field, "1")));
        outcome.getTooLong().forEach((value, size) -> Optional.ofNullable(sent.fieldHolding(value))
                .ifPresent(field -> sent.marked(field, State.OFFERED, UniqueValueMarkers.cut(value, size))));
    }

    // Each field the model types sent the type's plain value, unless the try changed it already; then the dates and
    // the values that fit a column the text shows
    void fromText(final TryOutcome outcome) {
        final String text = outcome.getText();
        outcome.getTyped().forEach((field, plain) -> {
            if (fields.containsKey(field) && !sent.changed().contains(field)) {
                plain(sent, field, plain);
            }
        });
        GivenDates.of(text, sent.values(), sent.firstBody().runDate()).forEach((field, day) -> {
            if (fields.containsKey(field)) {
                sent.offer(field, day, "a date the text gives");
            }
        });
        PatternDates.of(text, sent.values(), sent.firstBody().runDate()).entrySet().stream()
                .filter(guess -> !sent.changed().contains(guess.getKey()))
                .forEach(guess -> sent.moveTo(guess.getKey(), State.RUN_DATE,
                        SentValue.of(guess.getValue(), ValueSource.RUN_DATE)));
        ColumnFits.of(text, sent.values()).forEach((field, fit) -> sent.offer(field, fit, "a column the text shows"));
    }

    // The values the create's rules offer (see TakenValues), and those after a value of theirs that a field the
    // failure names holds, to a field left out only if named; the fields offered one
    Set<String> fromRules(final TryOutcome outcome, final Set<String> named) {
        final TakenValues taken = new TakenValues(fields, sent.firstBody().rules());
        final Map<String, String> offers = taken.offers(sent.values(), outcome);
        offers.keySet().removeIf(field -> !sent.sends(field) && !named.contains(field));
        offers.forEach((field, value) -> offered(field, value, "the create's rules"));
        taken.after(sent.values(), outcome).forEach((field, next) -> {
            if (named.contains(field) && offers.putIfAbsent(field, next) == null) {
                sent.states().reopen(field, State.OFFERED);
                offered(field, next, "the values after the one sent");
            }
        });
        return offers.keySet();
    }

    // The value offered, unless the try changed the field already. A field still holding a value offered before is
    // offered again: the code refused it
    void offered(final String field, final String value, final String by) {
        if (fields.containsKey(field) && !sent.changed().contains(field)) {
            if (sent.states().isIn(field, State.OFFERED) && !value.equals(sent.values().get(field))) {
                sent.states().reopen(field, State.OFFERED);
            }
            sent.offer(field, value, by);
        }
    }

    // A plain value in place of a marker the application rejected: a number no other field holds (see HeldMarkers)
    static boolean plain(final SentBody sent, final String field, final String value) {
        return sent.moveTo(field, State.PLAIN,
                SentValue.of(HeldMarkers.unheld(field, value, sent.values()), ValueSource.PLAIN));
    }
}
