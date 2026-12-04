package io.github.fiftieshousewife.airgap.localstart.explore;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The values the explorer gives a field, best first: the settings' value for its name, the page's own, a value its name
// suggests a form takes (a telephone's ten digits, an email address, a postcode, a date), values the application has
// answered with under a name like it (an id a list returned, for a field ending in id), then the edges: the made-up
// rows' text and number, empty, a date, zero, a negative and a long text. Tries go in rounds: every field at its best,
// then each field changed alone, in turn, so a new statement can be put down to the field that caused it. An optional
// field is sent only in its own turn. A form's button is sent pressed every time, and a field confirming another (a
// passwordConfirm, a password2) gets that field's value but in its own turn, so a form that checks they match acts.
// Besides JSON answers, the values a page's links and forms give a field are kept for fields of that name elsewhere,
// so a page that lists a group links its edit page's group, and a field named like it on another page gets it too. A
// hidden field gets the value the latest page gave a hidden field of its name, as a token the application checks
// against the last it issued, such as a CSRF token (one guarding against forged requests), must be.
final class Candidates {

    private static final List<String> EDGES = Arrays.asList("airgap", "1", "", "2000-01-01", "0", "-1",
            String.join("", Collections.nCopies(300, "x")));
    private static final Pattern ANSWERED = Pattern.compile(
            "\"(\\w+)\"\\s*:\\s*(?:\"([^\"\\\\]{1,64})\"|(-?\\d{1,18})\\b)");
    private static final int MOST_SEEN = 5;
    private static final String[][] HINTS = {{"phone", "0123456789"}, {"tel", "0123456789"},
        {"mail", "airgap@example.invalid"}, {"zip", "12345"}, {"post", "12345"}, {"date", "2000-01-01"},
        {"birth", "2000-01-01"}};

    private final Map<String, String> known;
    private final Map<String, Set<String>> seen = new HashMap<>();
    private final Map<String, String> latestHidden = new HashMap<>();
    private Map.Entry<String, String> changedLast;

    Candidates(final Map<String, String> known) {
        this.known = known;
    }

    // Keeps the values a JSON answer gives under each name, and those the routes a page names give their fields, a few
    // of each
    void harvest(final String body, final List<Route> named) {
        final Matcher value = ANSWERED.matcher(body);
        while (value.find()) {
            offer(value.group(1), value.group(2) != null ? value.group(2) : value.group(3));
        }
        named.forEach(route -> route.getFields().forEach((name, given) -> {
            offer(name, given);
            if (route.isHidden(name) && !given.isEmpty()) {
                latestHidden.put(name, given);
            }
        }));
    }

    private void offer(final String name, final String value) {
        final Set<String> values = seen.computeIfAbsent(name.toLowerCase(Locale.ROOT), each -> new LinkedHashSet<>());
        if (!value.isEmpty() && values.size() < MOST_SEEN) {
            values.add(value);
        }
    }

    // The field a try changes from its best value, or null for the try with every field at its best
    private static String changed(final Route route) {
        final List<String> names = new ArrayList<>(route.getFields().keySet());
        final int at = route.getTries() % (names.size() + 1) - 1;
        return at < 0 ? null : names.get(at);
    }

    // The field the last try changed from its best value, with the value it was given; null if none was
    Map.Entry<String, String> lastChanged() {
        return changedLast;
    }

    // A value the explorer makes up to try an edge, safe to show, as no setting nor page gave it
    static boolean isEdge(final String value) {
        return EDGES.contains(value);
    }

    Map<String, String> forTry(final Route route) {
        final Map<String, String> values = new LinkedHashMap<>();
        final List<String> names = new ArrayList<>(route.getFields().keySet());
        // Each round of tries starts with every field at its best, so a try that failed for a passing reason is tried
        // again; then each field in turn gets the next of its candidates, the others their best
        final int round = route.getTries() / (names.size() + 1);
        final String changed = changed(route);
        for (final String name : names) {
            if (name.equals(changed) || !route.isOptional(name)) {
                values.put(name, pick(candidatesFor(route, name), name.equals(changed), round));
            }
        }
        Confirmations.copy(values, changed);
        changedLast = changed == null ? null : new AbstractMap.SimpleImmutableEntry<>(changed, values.get(changed));
        values.putAll(route.getButton());
        return values;
    }

    // The best, or for the field changed this try, the next of its candidates in turn
    private static String pick(final List<String> each, final boolean changed, final int round) {
        return each.get(changed ? 1 + round % (each.size() - 1) : 0);
    }

    // A field's candidates; for a request that deletes, removes, locks, creates, adds or the like, none the settings
    // give, so the explorer never deletes or locks out the user it logs in as, nor tries to make it again
    private List<String> candidatesFor(final Route route, final String name) {
        final List<String> each = of(name, route.getFields().get(name));
        if (route.isNotForSettings()) {
            each.removeAll(known.values());
        }
        return each;
    }

    private List<String> of(final String field, final String given) {
        final Set<String> values = new LinkedHashSet<>();
        if (known.containsKey(field)) {
            values.add(known.get(field));
        }
        if (latestHidden.containsKey(field)) {
            values.add(latestHidden.get(field));
        }
        if (!given.isEmpty()) {
            values.add(given);
        }
        values.addAll(hinted(field));
        alike(field).forEach(name -> values.addAll(seen.getOrDefault(name, new LinkedHashSet<>())));
        values.addAll(EDGES);
        return new ArrayList<>(values);
    }

    // A value a field's name suggests a form will take: a telephone's ten digits, an email address, a postcode, a date
    private static List<String> hinted(final String field) {
        final String name = field.toLowerCase(Locale.ROOT);
        return Arrays.stream(HINTS).filter(hint -> name.contains(hint[0])).map(hint -> hint[1])
                .collect(Collectors.toList());
    }

    // Names a field's value may have been answered under: its own, its last part (staff.id: id), and id for one
    // ending in it (decidedzoneId)
    private static List<String> alike(final String field) {
        final String name = field.toLowerCase(Locale.ROOT);
        final String last = name.substring(name.lastIndexOf('.') + 1);
        return last.endsWith("id") ? Arrays.asList(name, last, "id") : Arrays.asList(name, last);
    }
}
