package io.github.fiftieshousewife.airgap.localstart.explore.creates.allowed;

import io.github.fiftieshousewife.airgap.localstart.explore.declared.Declared;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The values to offer each field whose value the constraints a validator's code checks don't take, by the last part
 * of its name: the closed set the code allows, when the value isn't in it, else the value fitted to the code's limits
 * (see AllowedValues). A number is fitted as a number whatever type the document gives the field, as the code's
 * limits are on what it parses. A field no constraint is on, or whose value meets them, is offered none.
 */
public final class CheckedOffers {

    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,18}(\\.\\d{1,18})?");

    private CheckedOffers() {
    }

    /**
     * @param types each field's type, by its name, as the document gives it
     * @param sent each field's value the last try sent, by its name
     * @param checks what the code checks, by each field's name, matched to a field sent by the last part of both
     * @return the values to offer each field the code doesn't take its value for
     */
    public static Map<String, Set<String>> of(final Map<String, String> types, final Map<String, String> sent,
            final Map<String, Declared> checks) {
        final Map<String, Declared> byPart = new LinkedHashMap<>();
        checks.forEach((name, declared) -> byPart.putIfAbsent(lastPart(name), declared));
        final Map<String, Set<String>> offers = new LinkedHashMap<>();
        sent.forEach((name, value) -> Optional.ofNullable(value).flatMap(given -> Optional.ofNullable(byPart.get(
                lastPart(name))).flatMap(declared -> offered(types.get(name), given, declared)))
                .ifPresent(offered -> offers.put(name, offered)));
        return offers;
    }

    private static String lastPart(final String name) {
        return name.substring(name.lastIndexOf('.') + 1);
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
