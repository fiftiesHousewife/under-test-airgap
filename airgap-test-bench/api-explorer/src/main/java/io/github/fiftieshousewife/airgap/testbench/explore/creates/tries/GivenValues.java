package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed.ClosedSets;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.ColumnFits;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.GivenDates;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.OtherSystems;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.PatternDates;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.SentBody.State;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
                .collect(Collectors.toList()).forEach(field -> sent.moveTo(field, State.FLIPPED, "false"));
        return true;
    }

    // Each field the model types sent the type's plain value, unless the try changed it already; then the dates and
    // the values that fit a column the text shows
    void fromText(final TryOutcome outcome) {
        final String text = outcome.getText();
        outcome.getTyped().forEach((field, plain) -> {
            if (fields.containsKey(field) && !sent.changed().contains(field)) {
                sent.plain(field, plain);
            }
        });
        GivenDates.of(text, sent.values(), sent.firstBody().runDate()).forEach((field, day) -> {
            if (fields.containsKey(field)) {
                sent.offer(field, day, "a date the text gives");
            }
        });
        PatternDates.of(text, sent.values(), sent.firstBody().runDate()).entrySet().stream()
                .filter(guess -> !sent.changed().contains(guess.getKey()))
                .forEach(guess -> sent.moveTo(guess.getKey(), State.RUN_DATE, guess.getValue()));
        ColumnFits.of(text, sent.values()).forEach((field, fit) -> sent.offer(field, fit, "a column the text shows"));
    }

    // The values offered, met with the field's own closed set (see ClosedSets), as every source's set meets there:
    // the field's example if they hold it and it wasn't sent it, as the document's example is evidence too; else the
    // first. A field still holding a value offered before, which these leave out, is offered again: the code refused it
    void offered(final String field, final Set<String> values, final String by) {
        if (fields.containsKey(field) && !sent.changed().contains(field)) {
            reopenRefused(field, values);
            final String example = fields.get(field).getExample();
            final List<String> allowed = ClosedSets.combined(Arrays.asList(new ArrayList<>(values),
                    fields.get(field).getAllowed()));
            (allowed.contains(example) && !sent.states().wasIn(field, State.EXAMPLE) ? Optional.of(example)
                    : allowed.stream().findFirst())
                    .ifPresent(value -> sent.offer(field, value, by));
        }
    }

    private void reopenRefused(final String field, final Set<String> values) {
        if (sent.states().isIn(field, State.OFFERED) && !values.contains(sent.values().get(field))) {
            sent.states().reopen(field, State.OFFERED);
        }
    }
}
