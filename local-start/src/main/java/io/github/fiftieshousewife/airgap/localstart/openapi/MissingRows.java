package io.github.fiftieshousewife.airgap.localstart.openapi;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * he fields a response says name a row that isn't there, such as {@code "Store with identifier 1 does not exist"} to
 * an order's create that sent {@code storeId=1}, or Hibernate ORM's {@code "Unable to find com.example.Store with id
 * 1"} and {@code "No row with the given identifier exists for entity [com.example.Store with id '1']"}, and in older
 * versions {@code "[com.example.Store#1]"}: each field sent with that id, or code, whose name holds the row's kind,
 * the word before "with", as {@code storeId} holds store. An API document lists fields an operation may take, and the
 * explorer gives each a value; one naming a row that isn't there fails the whole request. The explorer reads this
 * wording only when the request's SQL shows no lookup that found no row.
 */
public final class MissingRows {

    private static final List<Pattern> MISSING = Arrays.asList(Pattern.compile(
            "(\\w+) with (?:external )?(?:(?:identifier|id|code) )?(\\S+?)(?: does not exist| not found)",
            Pattern.CASE_INSENSITIVE), Pattern.compile("(?:unable to find|for entity \\[)\\s*([\\w$.]+)"
            + " with id '?([\\w-]+)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\[([\\w$.]+)#([\\w-]+)]"));

    private MissingRows() {
    }

    /**
     * @param response the response's body
     * @param sent the fields the request held, by name, with their values
     * @return those of them that name a row the response says isn't there
     */
    public static Set<String> named(final String response, final Map<String, String> sent) {
        final Set<String> names = new LinkedHashSet<>();
        missingIn(response).forEach(row -> sent.forEach((name, value) -> addIf(names, name,
                row.getValue().equals(value) && isOfKind(name, row.getKey()))));
        return names;
    }

    /**
     * @param response the response's body
     * @param sent the fields the request held, by name, with their values
     * @param foundNoRow the fields whose value a lookup in the request's SQL found no row for
     * @return those of them that name a row that isn't there: those the SQL shows and those the response names
     */
    public static Set<String> named(final String response, final Map<String, String> sent,
            final Set<String> foundNoRow) {
        final Set<String> shown = foundNoRow.stream().filter(sent::containsKey)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        shown.addAll(named(response, sent));
        return shown;
    }

    /**
     * @param response the response's body
     * @param sent the fields the request held, by name, with their values
     * @param foundNoRow the fields whose value a lookup in the request's SQL found no row for
     * @return those that hold an id the response says names no row, when none is named for the row's kind and the
     *     SQL shows none: any of them may be the one at fault
     */
    public static Set<String> holding(final String response, final Map<String, String> sent,
            final Set<String> foundNoRow) {
        return foundNoRow.stream().anyMatch(sent::containsKey) ? new LinkedHashSet<>() : holding(response, sent);
    }

    /**
     * @param status the response's status
     * @param response the response's body
     * @param foundNoRow the fields whose value a lookup in the request's SQL found no row for
     * @return those to trust: all of them after a 404, or after a rejection naming no field; else none, since a
     *     lookup that found no row may have been the good outcome, as a check that an email isn't taken is
     */
    public static Set<String> trusted(final int status, final String response, final Set<String> foundNoRow) {
        return status == 404 || Rejections.firstNamed(response).isEmpty() ? foundNoRow : Collections.emptySet();
    }

    private static Set<String> holding(final String response, final Map<String, String> sent) {
        final Set<String> names = new LinkedHashSet<>();
        if (named(response, sent).isEmpty()) {
            missingIn(response).forEach(row -> sent.forEach((name, value) -> addIf(names, name,
                    row.getValue().equals(value))));
        }
        return names;
    }

    private static void addIf(final Set<String> names, final String name, final boolean holds) {
        if (holds) {
            names.add(name);
        }
    }

    // Each row the response says isn't there, as its kind, in lower case, and its id
    private static List<Map.Entry<String, String>> missingIn(final String response) {
        final List<Map.Entry<String, String>> rows = new ArrayList<>();
        MISSING.forEach(pattern -> {
            final Matcher missing = pattern.matcher(response);
            while (missing.find()) {
                final String kind = missing.group(1);
                rows.add(new AbstractMap.SimpleImmutableEntry<>(kind.substring(kind.lastIndexOf('.') + 1)
                        .toLowerCase(Locale.ROOT), missing.group(2)));
            }
        });
        return rows;
    }

    // A field named for its kind in any case: storeId for the store
    private static boolean isOfKind(final String name, final String kind) {
        return name.toLowerCase(Locale.ROOT).contains(kind);
    }
}
