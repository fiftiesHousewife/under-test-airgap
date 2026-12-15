package io.github.fiftieshousewife.airgap.localstart.explore.types;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The values for a field a message says was sent a value of the wrong type: the values it lists, as Jackson lists an
 * enum's, or the plain value of the type it names (see JavaTypes). The messages are patterns kept as data,
 * {@code typed-messages.json} beside this class (schema/airgap-typed-messages.schema.json), for Jackson, Spring,
 * Gson and the JDK; the field is the one sent the value the message quotes, or else the one it names.
 */
public final class TypedMessages {

    private static final String FILE = "typed-messages.json";
    private static final Map<Pattern, Map<String, String>> PATTERNS = read();
    private static final Pattern LISTED_APART = Pattern.compile("\\s*,\\s*");

    private TypedMessages() {
    }

    /**
     * @param text the response's text and the exception's
     * @param sent the values the try sent, by field
     * @return the values each message lists for a field, as Jackson lists an enum's, by field
     */
    public static Map<String, Set<String>> listed(final String text, final Map<String, String> sent) {
        return matched(text, sent, true);
    }

    /**
     * @param text the response's text and the exception's
     * @param sent the values the try sent, by field
     * @return the plain value of the type each message names for a field, by field
     */
    public static Map<String, String> plain(final String text, final Map<String, String> sent) {
        final Map<String, String> plain = new LinkedHashMap<>();
        matched(text, sent, false).forEach((field, values) -> plain.put(field, values.iterator().next()));
        return plain;
    }

    private static Map<String, Set<String>> matched(final String text, final Map<String, String> sent,
            final boolean listing) {
        final Map<String, Set<String>> offered = new LinkedHashMap<>();
        PATTERNS.forEach((pattern, types) -> {
            final Matcher message = pattern.matcher(text);
            while (message.find()) {
                if (group(message, "values").isPresent() == listing) {
                    fieldOf(message, sent).ifPresent(field -> valuesOf(message, types)
                            .ifPresent(values -> offered.putIfAbsent(field, values)));
                }
            }
        });
        return offered;
    }

    // The one field sent the value the message quotes, as a nested field's message may name only its outer field;
    // else the field it names, by its name or, if one field's path ends in it, that field
    private static Optional<String> fieldOf(final Matcher message, final Map<String, String> sent) {
        final List<String> quoted = group(message, "value").map(value -> sent.entrySet().stream()
                .filter(each -> value.equals(each.getValue())).map(Map.Entry::getKey).collect(Collectors.toList()))
                .orElse(Collections.<String>emptyList());
        if (quoted.size() == 1) {
            return Optional.of(quoted.get(0));
        }
        return group(message, "field").flatMap(named -> sent.containsKey(named) ? Optional.of(named)
                : only(sent.keySet().stream().filter(field -> field.endsWith("." + named))
                        .collect(Collectors.toList())));
    }

    private static Optional<String> only(final List<String> fields) {
        return fields.size() == 1 ? Optional.of(fields.get(0)) : Optional.empty();
    }

    private static Optional<Set<String>> valuesOf(final Matcher message, final Map<String, String> types) {
        final Optional<String> listed = group(message, "values");
        if (listed.isPresent()) {
            return Optional.of(new LinkedHashSet<>(Arrays.asList(LISTED_APART.split(listed.get().trim()))));
        }
        return group(message, "type").map(type -> plainOf(types.getOrDefault(type, type)))
                .filter(plain -> !plain.isEmpty()).map(Collections::singleton);
    }

    private static String plainOf(final String type) {
        return JavaTypes.plainOfJava(type).orElse("");
    }

    private static Optional<String> group(final Matcher message, final String name) {
        try {
            return Optional.ofNullable(message.group(name));
        } catch (IllegalArgumentException noGroup) {
            return Optional.empty();
        }
    }

    private static Map<Pattern, Map<String, String>> read() {
        final Map<Pattern, Map<String, String>> patterns = new LinkedHashMap<>();
        TableFile.rows(FILE, "messages").forEach(row -> patterns.put(Pattern.compile(Values.text(row, "pattern", ""),
                Pattern.DOTALL), typesOf(row)));
        return patterns;
    }

    private static Map<String, String> typesOf(final Map<?, ?> row) {
        final Map<String, String> types = new LinkedHashMap<>();
        if (row.get("types") instanceof Map) {
            ((Map<?, ?>) row.get("types")).forEach((word, java) -> types.put(String.valueOf(word),
                    String.valueOf(java)));
        }
        return types;
    }
}
