package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.allowed.ClosedSets;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.ColumnFits;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.ExpectedValues;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.GivenDates;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.NumberInputs;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.OtherSystems;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.PatternDates;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.SentBody.State;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.explore.types.TypedMessages;
import io.github.fiftieshousewife.airgap.localstart.openapi.errors.OfferedValues;
import io.github.fiftieshousewife.airgap.localstart.openapi.errors.Rejections;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// The values a failure gives fields: those it offers a field, the first of them once, and those a message naming the
// type a field takes gives it (see TypedMessages); a number to one it says isn't a
// valid number (see NumberInputs); a date in the range it states or on the side of the run's date it asks for (see
// GivenDates), or written in a date pattern another field sent that it quotes (see PatternDates); and the most
// characters it says a field takes, as "`shortName` exceeds max length of 4" does, the field's value cut to that many,
// a marker cut short still a marker (see UniqueValueMarkers#cut); and a value that fits the column the database said a
// field's value was too long for (see ColumnFits); the value an error that names no field expected (see ExpectedValues)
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

    void fromText(final String text, final String thrown) {
        OfferedValues.of(text, sent.values()).forEach(this::offered);
        typed(Objects.toString(text, "") + "\n" + Objects.toString(thrown, ""));
        NumberInputs.named(text, fields.keySet()).stream().filter(field -> !sent.changed().contains(field))
                .forEach(field -> sent.moveTo(field, State.PLAIN, NumberInputs.PLAIN));
        GivenDates.of(text, sent.values(), sent.firstBody().runDate()).forEach((field, day) -> {
            if (fields.containsKey(field)) {
                sent.moveTo(field, State.OFFERED, day);
            }
        });
        PatternDates.of(text, sent.values(), sent.firstBody().runDate())
                .forEach((field, day) -> sent.moveTo(field, State.RUN_DATE, day));
        ColumnFits.of(text, sent.values()).forEach((field, fit) -> sent.moveTo(field, State.OFFERED, fit));
        ExpectedValues.of(text, sent.values()).forEach((field, value) -> sent.moveTo(field, State.OFFERED, value));
        Rejections.mostCharacters(text, sent.values()).forEach(this::cut);
    }

    // The values a message naming the type a field takes gives it: those it lists, offered; else the type's plain
    // value, sent as a number's is, so a lookup that finds no row for it moves the field on
    private void typed(final String text) {
        TypedMessages.listed(text, sent.values()).forEach(this::offered);
        TypedMessages.plain(text, sent.values()).forEach((field, plain) -> {
            if (fields.containsKey(field) && !sent.changed().contains(field)) {
                sent.moveTo(field, State.PLAIN, plain);
            }
        });
    }

    private void cut(final String field, final int most) {
        final String value = sent.values().get(field);
        if (fields.containsKey(field) && value != null && value.length() > most) {
            sent.moveTo(field, State.OFFERED, UniqueValueMarkers.cut(value, most));
        }
    }

    // The values offered, met with the field's own closed set (see ClosedSets), as every source's set meets there:
    // the field's example if they hold it and it wasn't sent it, as the document's example is evidence too; else the
    // first
    void offered(final String field, final Set<String> values) {
        if (fields.containsKey(field) && !sent.changed().contains(field)) {
            final String example = fields.get(field).getExample();
            final List<String> allowed = ClosedSets.combined(Arrays.asList(new ArrayList<>(values),
                    fields.get(field).getAllowed()));
            (allowed.contains(example) && !sent.states().wasIn(field, State.EXAMPLE) ? Optional.of(example)
                    : allowed.stream().findFirst())
                    .ifPresent(value -> sent.moveTo(field, State.OFFERED, value));
        }
    }
}
