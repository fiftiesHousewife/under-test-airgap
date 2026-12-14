package io.github.fiftieshousewife.airgap.localstart.openapi.errors;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The errors a response's body holds, each as the field it names and its texts, in the formats frameworks give them:
// an object holding the field's name under a naming key (Spring's field, RFC 7807's name, RFC 9457's pointer,
// JSON:API's source), and an object whose values are lists of messages, keyed by field, as the body or under errors
// (ASP.NET Core's errors). An object naming no field, such as a body holding only a message, is an error with an empty
// name; one naming several, as "accountToCredit,creditTags", an error for each. A name not written as a field's path,
// such as a parser's message an application put in its place, names none.
final class ErrorEntries {

    static final List<String> NAMING_KEYS = Arrays.asList("parameterName", "parameter", "param", "field",
            "fieldName", "property", "propertyName", "propertyPath", "name", "path", "pointer");

    private static final Pattern FIELD_PATH = Pattern.compile("[\\w$.\\[\\]-]+");

    private ErrorEntries() {
    }

    static List<ErrorEntry> of(final String response) {
        final List<ErrorEntry> entries = new ArrayList<>();
        final Object body = parsed(response);
        within("errors", body, entries);
        return entries;
    }

    private static void within(final Object key, final Object node, final List<ErrorEntry> entries) {
        if (node instanceof Collection) {
            ((Collection<?>) node).forEach(each -> within(key, each, entries));
        } else if (node instanceof Map && !"source".equals(key)) {
            inObject(String.valueOf(key), (Map<?, ?>) node, entries);
        }
    }

    // An object under errors, or the body itself, may be keyed by field; RFC 7807's invalid-params name their fields
    private static void inObject(final String key, final Map<?, ?> node, final List<ErrorEntry> entries) {
        if ("errors".equals(key) && isKeyedByField(node)) {
            byField(node, entries);
        } else {
            Arrays.stream(nameIn(node, "invalid-params".equals(key)).split(",")).map(String::trim).forEach(name ->
                    entries.add(new ErrorEntry(FIELD_PATH.matcher(name).matches() ? name : "", textsOf(node), node)));
            node.forEach((inner, value) -> within(inner, value, entries));
        }
    }

    private static void byField(final Map<?, ?> node, final List<ErrorEntry> entries) {
        node.forEach((field, messages) -> entries.add(new ErrorEntry(String.valueOf(field).startsWith("$") ? ""
                : String.valueOf(field), joined((Collection<?>) messages), Collections.emptyMap())));
    }

    // ASP.NET Core's errors: {"Value": ["The Value field is required."]}
    private static boolean isKeyedByField(final Map<?, ?> node) {
        return !node.isEmpty() && node.values().stream().allMatch(value -> value instanceof Collection
                && !((Collection<?>) value).isEmpty() && ((Collection<?>) value).stream()
                .allMatch(String.class::isInstance));
    }

    // A field's name under a naming key: name only where it names one, as in invalid-params, since elsewhere it may
    // name the error; path only as a property's path, not a request's, /orders
    private static String nameIn(final Map<?, ?> entry, final boolean nameIsAField) {
        final Object source = entry.get("source");
        if (source instanceof Map) {
            return nameIn((Map<?, ?>) source, false);
        }
        return NAMING_KEYS.stream().filter(key -> nameIsAField || !"name".equals(key))
                .filter(key -> !"path".equals(key) || !String.valueOf(entry.get(key)).startsWith("/")).map(entry::get)
                .filter(String.class::isInstance).map(String.class::cast).filter(name -> !name.isEmpty())
                .map(ErrorEntries::dotted).findFirst().orElse("");
    }

    // A JSON pointer as a dotted path: #/profile/color as profile.color
    private static String dotted(final String name) {
        return name.startsWith("#/") || name.startsWith("/")
                ? name.substring(name.indexOf('/') + 1).replace('/', '.') : name;
    }

    private static String textsOf(final Map<?, ?> entry) {
        return entry.values().stream().filter(String.class::isInstance).map(String.class::cast)
                .collect(Collectors.joining("\n"));
    }

    private static String joined(final Collection<?> messages) {
        return messages.stream().map(String.class::cast).collect(Collectors.joining("\n"));
    }

    private static Object parsed(final String response) {
        try {
            return JsonText.parse(response);
        } catch (IllegalArgumentException notJson) {
            return null;
        }
    }
}
