package io.github.fiftieshousewife.airgap.localstart.openapi;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The fields to send every time after an operation was responded to with 400: each field the response names, under a
 * key such as {@code parameterName} or {@code field}, that wasn't sent, since many APIs name a mandatory field that is
 * missing, even one no document gives; a path to it, as bean validation names one, by its last part. A named field
 * that was sent had a value the application didn't accept, or isn't one it takes: it keeps its own turns, with other
 * values, and isn't added to every request.
 */
public final class Rejections {

    private static final Pattern NOT_TAKEN = Pattern.compile("(?<!value )(?:is )?not supported(?! value)"
            + "|unsupported(?! value)|unrecogni[sz]ed|not allowed"
            + "|cannot (also )?be provided|must not be (provided|present|sent)", Pattern.CASE_INSENSITIVE);
    private static final Pattern NOT_VALID = Pattern.compile("invalid|not a valid|unsupported value|cannot be parsed"
            + "|must be an?"
            + " (number|integer|decimal|boolean|date)", Pattern.CASE_INSENSITIVE);
    private static final List<String> NAMING_KEYS = Arrays.asList("parameterName", "parameter", "param", "field",
            "fieldName", "property", "propertyName");

    private Rejections() {
    }

    /**
     * @param operation the operation responded to with 400
     * @param response the response's body
     * @param sent the fields the request held
     * @return the fields to send every time from now: none in its path, which are always sent
     */
    public static Set<String> toSend(final Operation operation, final String response, final Set<String> sent) {
        final Set<String> named = new LinkedHashSet<>();
        named(parsed(response), named);
        final Set<String> names = new LinkedHashSet<>();
        named.forEach(name -> names.add(asAField(operation, name)));
        names.removeIf(name -> operation.isInPath(name) || sent.contains(name));
        return names;
    }

    // A name as the operation's field: a path such as bean validation gives, executeCommand.request.date, that names
    // none of its fields is the last part of it, date
    private static String asAField(final Operation operation, final String name) {
        return operation.fields().containsKey(name) ? name : name.substring(name.lastIndexOf('.') + 1);
    }

    /**
     * The fields a 400 names as ones the application doesn't take, or not with the others sent, such as
     * {@code "The parameter fullname cannot also be provided when firstname is populated"}: an API document lists
     * every field an operation takes, but not which can't go together, nor those a version of the application
     * dropped.
     *
     * @param response the response's body
     * @param sent the fields the request held
     * @return those of them to send only in their own turn from now
     */
    public static Set<String> toSendAlone(final String response, final Set<String> sent) {
        return namedWhere(NOT_TAKEN, response, sent);
    }

    /**
     * The fields a 400 names as holding a value the application can't read, such as {@code "The parameter
     * repaymentEvery has value: true which is invalid integer value"}: an API document's example may be wrong.
     *
     * @param response the response's body
     * @param sent the fields the request held
     * @return those of them whose value sent isn't to be sent again
     */
    public static Set<String> withValuesNotValid(final String response, final Set<String> sent) {
        return namedWhere(NOT_VALID, response, sent);
    }

    private static Set<String> namedWhere(final Pattern saying, final String response, final Set<String> sent) {
        final Set<String> names = new LinkedHashSet<>();
        namedWhere(saying, parsed(response), names);
        names.retainAll(sent);
        return names;
    }

    /**
     * @param response a response's body
     * @return the first field it names under a naming key, or empty: the field a 400 was about, for a test's name
     */
    public static String firstNamed(final String response) {
        final Set<String> names = new LinkedHashSet<>();
        named(parsed(response), names);
        return names.isEmpty() ? "" : names.iterator().next();
    }

    // Each text under a naming key, at any depth
    private static void named(final Object node, final Set<String> names) {
        if (node instanceof Map) {
            ((Map<?, ?>) node).forEach((key, value) -> namedAt(key, value, names));
        } else if (node instanceof Collection) {
            ((Collection<?>) node).forEach(each -> named(each, names));
        }
    }

    // Each name in an entry whose text says what the pattern matches, at any depth
    private static void namedWhere(final Pattern saying, final Object node, final Set<String> names) {
        if (node instanceof Map) {
            final Map<?, ?> entry = (Map<?, ?>) node;
            if (says(saying, entry)) {
                entry.forEach((key, value) -> addIfAName(key, value, names));
            }
            entry.values().forEach(value -> namedWhere(saying, value, names));
        } else if (node instanceof Collection) {
            ((Collection<?>) node).forEach(each -> namedWhere(saying, each, names));
        }
    }

    private static boolean says(final Pattern saying, final Map<?, ?> entry) {
        return entry.values().stream().anyMatch(value -> value instanceof String
                && saying.matcher((String) value).find());
    }

    private static void addIfAName(final Object key, final Object value, final Set<String> names) {
        if (isAName(key, value)) {
            names.add((String) value);
        }
    }

    private static void namedAt(final Object key, final Object value, final Set<String> names) {
        addIfAName(key, value, names);
        named(value, names);
    }

    private static boolean isAName(final Object key, final Object value) {
        return NAMING_KEYS.contains(String.valueOf(key)) && value instanceof String && !((String) value).isEmpty();
    }

    private static Object parsed(final String response) {
        try {
            return JsonText.parse(response);
        } catch (IllegalArgumentException notJson) {
            return null;
        }
    }
}
