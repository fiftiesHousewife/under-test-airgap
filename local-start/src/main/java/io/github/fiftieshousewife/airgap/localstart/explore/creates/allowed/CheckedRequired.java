package io.github.fiftieshousewife.airgap.localstart.explore.creates.allowed;

import io.github.fiftieshousewife.airgap.localstart.explore.declared.Declared;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The fields a validator's code requires that a try didn't send, with the type its checks show and a value that meets
 * them. Only a name of the body's top level is added: one inside a list or an object is left to the field that holds
 * it. A field is taken as sent when a field sent has the same last part to its name.
 */
public final class CheckedRequired {

    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,18}(\\.\\d{1,18})?");
    private static final List<String> NUMBER_KEYS = Arrays.asList("minimum", "maximum", "exclusiveMinimum",
            "exclusiveMaximum");

    private CheckedRequired() {
    }

    /**
     * @param sent the names of the fields the try sent
     * @param checks what the code checks, by each field's name
     * @return the type of each required field not sent, by its name
     */
    public static Map<String, String> of(final Collection<String> sent, final Map<String, Declared> checks) {
        final Set<String> sentParts = sent.stream().map(name -> name.substring(name.lastIndexOf('.') + 1))
                .collect(Collectors.toSet());
        final Map<String, String> missing = new LinkedHashMap<>();
        checks.forEach((name, declared) -> {
            if (declared.isRequired() && name.indexOf('.') < 0 && !sentParts.contains(name)) {
                missing.put(name, typeOf(declared));
            }
        });
        return missing;
    }

    /**
     * @param declared what the code checks on one field, or null
     * @return a value that meets them, when they bound a number or close a set: the first of the set, else 1 brought
     *     within the range
     */
    public static Optional<String> example(final Declared declared) {
        if (declared == null || "string".equals(typeOf(declared))) {
            return Optional.empty();
        }
        return new AllowedValues("number", declared.getAllowed(), declared.getLimits()).fitted("1");
    }

    private static String typeOf(final Declared declared) {
        if (!declared.getAllowed().isEmpty()) {
            return declared.getAllowed().stream().allMatch(NUMBER.asPredicate()) ? "integer" : "string";
        }
        return Collections.disjoint(declared.getLimits().keySet(), NUMBER_KEYS) ? "string" : "number";
    }
}
