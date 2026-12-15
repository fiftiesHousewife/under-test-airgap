package io.github.fiftieshousewife.airgap.localstart.explore.creates.allowed;

import io.github.fiftieshousewife.airgap.localstart.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.localstart.openapi.errors.FieldPaths;
import java.util.AbstractMap;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The values to offer each field whose value the constraints a validator's code checks don't take, the field found
 * by the name the code checks it by (see FieldPaths): the closed set the code allows, when the value isn't in it, else
 * the value fitted to the code's limits (see AllowedValues). A number is fitted as a number whatever type the document
 * gives the field, as the code's limits are on what it parses. A field no constraint is on, or whose value meets them,
 * is offered none.
 */
public final class CheckedOffers {

    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,18}(\\.\\d{1,18})?");

    private CheckedOffers() {
    }

    /**
     * @param types each field's type, by its name, as the document gives it
     * @param sent each field's value the last try sent, by its name
     * @param checks what the code checks, by the name or path the code reads each field by
     * @return the values to offer each field the code doesn't take its value for
     */
    public static Map<String, Set<String>> of(final Map<String, String> types, final Map<String, String> sent,
            final Map<String, Declared> checks) {
        final Map<String, Set<String>> offers = new LinkedHashMap<>();
        checks.forEach((name, declared) -> FieldPaths.in(name, sent.keySet())
                .filter(field -> sent.get(field) != null && !offers.containsKey(field))
                .flatMap(field -> offered(types.get(field), sent.get(field), declared)
                        .map(offered -> new AbstractMap.SimpleEntry<>(field, offered)))
                .ifPresent(offer -> offers.put(offer.getKey(), offer.getValue())));
        return offers;
    }

    private static Optional<Set<String>> offered(final String type, final String value, final Declared declared) {
        if (!declared.getAllowed().isEmpty()) {
            return declared.getAllowed().contains(value) ? Optional.empty()
                    : Optional.of(new LinkedHashSet<>(declared.getAllowed()));
        }
        return new AllowedValues(NUMBER.matcher(value).matches() ? "number" : type, Collections.emptyList(),
                declared.getLimits()).fitted(value).filter(fitted -> !fitted.equals(value))
                .map(Collections::singleton);
    }
}
