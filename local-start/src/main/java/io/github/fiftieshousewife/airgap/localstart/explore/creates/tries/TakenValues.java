package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// The values to offer each text field whose value isn't among those the application's code takes for the last part
// of its name (see CodeValues). A field of another type is left alone: an enum's constant is sent as its name, which
// only a text field takes
final class TakenValues {

    private TakenValues() {
    }

    static Map<String, Set<String>> offers(final Map<String, Field> fields, final Map<String, String> sent,
            final Map<String, List<String>> taken) {
        final Map<String, Set<String>> offers = new LinkedHashMap<>();
        fields.forEach((name, field) -> Optional.ofNullable(taken.get(name.substring(name.lastIndexOf('.') + 1)))
                .filter(values -> isText(field) && !values.contains(sent.get(name)))
                .ifPresent(values -> offers.put(name, new LinkedHashSet<>(values))));
        return offers;
    }

    private static boolean isText(final Field field) {
        final String type = field.getType();
        return type == null || type.isEmpty() || "string".equals(type);
    }
}
