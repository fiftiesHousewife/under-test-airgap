package io.github.fiftieshousewife.airgap.localstart.openapi;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The fields a response says name a row that isn't there, such as {@code "Group with identifier 1 does not exist"}
 * or {@code "PaymentType with 19 does not exist"}
 * to a client's create that sent {@code groupId=1}: each field sent with that id, or code, whose name holds the row's
 * kind. The kind is the word before "with", as {@code groupId} holds group, or the name the row is under, as
 * {@code clientTypeId} holds ClientType in {@code "Code value with identifier 1 does not exist for a code with name
 * ClientType"}. An API document lists fields an operation may take, and the explorer gives each a value; one naming a
 * row nothing has made fails the whole request.
 */
public final class MissingRows {

    private static final Pattern MISSING = Pattern.compile(
            "(\\w+) with (?:external )?(?:(?:identifier|id|code) )?(\\S+?)(?: does not exist| not found)"
                    + "(?: for an? \\w+ with name (\\w+))?",
            Pattern.CASE_INSENSITIVE);

    private MissingRows() {
    }

    /**
     * @param response the response's body
     * @param sent the fields the request held, by name, with their values
     * @return those of them that name a row the response says isn't there
     */
    public static Set<String> named(final String response, final Map<String, String> sent) {
        final Set<String> names = new LinkedHashSet<>();
        final Matcher missing = MISSING.matcher(response);
        while (missing.find()) {
            final String kind = kindOf(missing);
            final String id = missing.group(2);
            sent.forEach((name, value) -> {
                if (id.equals(value) && isOfKind(name, kind)) {
                    names.add(name);
                }
            });
        }
        return names;
    }

    // The name the row is under, if the response gives one, else the word before "with"
    private static String kindOf(final Matcher missing) {
        return (missing.group(3) == null ? missing.group(1) : missing.group(3)).toLowerCase(Locale.ROOT);
    }

    // A field named for its kind in any case: officeId for the office
    private static boolean isOfKind(final String name, final String kind) {
        return name.toLowerCase(Locale.ROOT).contains(kind);
    }
}
