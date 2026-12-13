package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.allowed.CheckedOffers;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// The values to offer each text field whose value isn't among those the application's code takes for the last part
// of its name (see CodeValues). A field of another type is left alone: an enum's constant is sent as its name, which
// only a text field takes. Then the values to offer each field whose value a validator's checks don't take, of any
// type (see CheckedOffers), over those
final class TakenValues {

    private TakenValues() {
    }

    static Map<String, Set<String>> offers(final Map<String, Field> fields, final Map<String, String> sent,
            final TryOutcome outcome) {
        final Map<String, List<String>> taken = outcome.getCodeValues();
        final Map<String, Set<String>> offers = new LinkedHashMap<>();
        fields.forEach((name, field) -> Optional.ofNullable(taken.get(name.substring(name.lastIndexOf('.') + 1)))
                .filter(values -> isText(field) && !values.contains(sent.get(name)))
                .ifPresent(values -> offers.put(name, new LinkedHashSet<>(values))));
        final Map<String, String> types = new LinkedHashMap<>();
        fields.forEach((name, field) -> types.put(name, field.getType()));
        offers.putAll(CheckedOffers.of(types, sent, outcome.getCodeChecks()));
        return offers;
    }

    private static boolean isText(final Field field) {
        final String type = field.getType();
        return type == null || type.isEmpty() || "string".equals(type);
    }
}
