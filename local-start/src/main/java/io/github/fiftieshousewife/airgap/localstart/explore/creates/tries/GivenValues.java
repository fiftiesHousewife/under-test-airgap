package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.GivenDates;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.text.NumberInputs;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.SentBody.State;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.openapi.OfferedValues;
import io.github.fiftieshousewife.airgap.localstart.openapi.Rejections;
import java.util.Map;
import java.util.Set;

// The values a failure gives fields: those it offers a field, the first of them once; a number to one it says isn't a
// valid number (see NumberInputs); a date in the range it states or on the side of the run's date it asks for (see
// GivenDates); and the most characters it says a field takes, as "`shortName` exceeds max length of 4" does, the
// field's value cut to that many, a marker cut short still a marker (see UniqueValueMarkers#cut)
final class GivenValues {

    private final Map<String, Field> fields;
    private final SentBody sent;

    GivenValues(final Map<String, Field> fields, final SentBody sent) {
        this.fields = fields;
        this.sent = sent;
    }

    void fromText(final String text) {
        OfferedValues.of(text, sent.values()).forEach(this::offered);
        NumberInputs.named(text, fields.keySet()).stream().filter(field -> !sent.changed().contains(field))
                .forEach(field -> sent.moveTo(field, State.PLAIN, NumberInputs.PLAIN));
        GivenDates.of(text, sent.values(), sent.firstBody().runDate()).forEach((field, day) -> {
            if (fields.containsKey(field)) {
                sent.moveTo(field, State.OFFERED, day);
            }
        });
        Rejections.mostCharacters(text, sent.values()).forEach((field, most) -> {
            final String value = sent.values().get(field);
            if (fields.containsKey(field) && value != null && value.length() > most) {
                sent.moveTo(field, State.OFFERED, UniqueValueMarkers.cut(value, most));
            }
        });
    }

    void offered(final String field, final Set<String> values) {
        if (fields.containsKey(field) && !sent.changed().contains(field)) {
            values.stream().findFirst().ifPresent(value -> sent.moveTo(field, State.OFFERED, value));
        }
    }
}
