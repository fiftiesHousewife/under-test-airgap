package io.github.fiftieshousewife.airgap.localstart.explore;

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

// The values the explorer gives a field, best first: the settings' value for its name, the page's own, a value its name
// suggests a form takes (a telephone's ten digits, an email address, a postcode, a date), values the application has
// answered with under a name like it (an id a list returned, for a field ending in id), then the edges: the made-up
// rows' text and number, empty, a date, zero, a negative and a long text. Tries go in rounds: every field at its best,
// then each field changed alone, in turn, so a new statement can be put down to the field that caused it. An optional
// field is sent only in its own turn.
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

    Candidates(final Map<String, String> known) {
        this.known = known;
    }

    // Keeps the values a JSON answer gives under each name, a few of each
    void harvest(final String body) {
        final Matcher value = ANSWERED.matcher(body);
        while (value.find()) {
            final Set<String> values = seen.computeIfAbsent(value.group(1).toLowerCase(Locale.ROOT),
                    name -> new LinkedHashSet<>());
            if (values.size() < MOST_SEEN) {
                values.add(value.group(2) != null ? value.group(2) : value.group(3));
            }
        }
    }

    Map<String, String> forTry(final Route route) {
        final Map<String, String> values = new LinkedHashMap<>();
        final List<String> names = new ArrayList<>(route.getFields().keySet());
        // Each round of tries starts with every field at its best, so a try that failed for a passing reason is tried
        // again; then each field in turn gets the next of its candidates, the others their best
        final int round = route.getTries() / (names.size() + 1);
        final int changed = route.getTries() % (names.size() + 1) - 1;
        for (int at = 0; at < names.size(); at++) {
            final String name = names.get(at);
            if (at == changed || !route.isOptional(name)) {
                values.put(name, pick(of(name, route.getFields().get(name)), at == changed, round));
            }
        }
        return values;
    }

    // The best, or for the field changed this try, the next of its candidates in turn
    private static String pick(final List<String> each, final boolean changed, final int round) {
        return each.get(changed ? 1 + round % (each.size() - 1) : 0);
    }

    private List<String> of(final String field, final String given) {
        final Set<String> values = new LinkedHashSet<>();
        if (known.containsKey(field)) {
            values.add(known.get(field));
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
        final List<String> values = new ArrayList<>();
        for (final String[] hint : HINTS) {
            if (name.contains(hint[0])) {
                values.add(hint[1]);
            }
        }
        return values;
    }

    // Names a field's value may have been answered under: its own, its last part (staff.id: id), and id for one
    // ending in it (decidedzoneId)
    private static List<String> alike(final String field) {
        final String name = field.toLowerCase(Locale.ROOT);
        final String last = name.substring(name.lastIndexOf('.') + 1);
        return last.endsWith("id") ? Arrays.asList(name, last, "id") : Arrays.asList(name, last);
    }
}
