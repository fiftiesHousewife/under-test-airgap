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
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The values the explorer gives a field, best first: the settings', a token's (see Tokens), the page's own, one its
// name suggests (a telephone's digits, an email address, a date), values the application gave under a name like it (an
// id a list returned, a user's name a link gave), then edges: made-up text and number, empty, a date, zero, a negative,
// a long text. Tries go in rounds, started again when the route gains a field: every field at its best, then each
// changed alone, so a new statement can be put down to its field; an optional field is sent only in its own turn. A
// form's button is sent pressed; a field confirming another (passwordConfirm) gets its value but in its own turn.
final class Candidates {

    private static final List<String> EDGES = Arrays.asList("airgap", "1", "", "2000-01-01", "0", "-1",
            String.join("", Collections.nCopies(300, "x")));
    private static final Pattern ANSWERED = Pattern.compile(
            "\"(\\w+)\"\\s*:\\s*(?:\"([^\"\\\\]{1,64})\"|(-?\\d{1,18})\\b)");
    private static final int MOST_SEEN = 5;

    private final Map<String, String> known;
    private final Map<String, Set<String>> seen = new HashMap<>();
    private final Tokens tokens;
    @Getter(AccessLevel.PACKAGE)
    private Map.Entry<String, String> lastChanged;

    Candidates(final Map<String, String> known) {
        this(known, name -> Optional.empty());
    }

    Candidates(final Map<String, String> known, final Function<String, Optional<String>> cookies) {
        this.known = known;
        this.tokens = new Tokens(cookies);
    }

    // Keeps a few values each name has in a JSON answer or the fields of the routes a page names, and its tokens
    void harvest(final Page page, final List<Route> named) {
        final Matcher value = ANSWERED.matcher(page.getBody());
        while (value.find()) {
            offer(value.group(1), value.group(2) != null ? value.group(2) : value.group(3));
        }
        named.forEach(route -> route.getFields().forEach(this::offer));
        tokens.shown(page.getUrl().toString(), named);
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
        final int at = route.roundTries() % (names.size() + 1) - 1;
        return at < 0 ? null : names.get(at);
    }

    // Whether a GET's fields each have a value the application gave (a page's, a link's, an answer's), or its name
    // suggests: one that has none yet waits, so a page that needs a row's name, which a list page shows, gets it. A
    // form, whose empty fields are a person's to fill in, and a route the settings give values for, such as a login,
    // never wait
    boolean isReady(final Route route) {
        return !"GET".equals(route.getMethod()) || route.getFields().keySet().stream().anyMatch(known::containsKey)
                || route.getFields().entrySet().stream().allMatch(field -> route.isOptional(field.getKey())
                        || hasValue(field.getKey(), field.getValue()));
    }

    private boolean hasValue(final String name, final String given) {
        return !given.isEmpty() || !Names.hinted(name).isEmpty() || Names.alike(name)
                .stream().anyMatch(alike -> !seen.getOrDefault(alike, Collections.emptySet()).isEmpty());
    }

    // A value the explorer makes up to try an edge, safe to show, as no setting nor page gave it
    static boolean isEdge(final String value) {
        return EDGES.contains(value);
    }

    Map<String, String> forTry(final Route route) {
        final Map<String, String> values = new LinkedHashMap<>();
        final List<String> names = new ArrayList<>(route.getFields().keySet());
        // A round's first try has every field at its best, so one failed for a passing reason is tried again
        final int round = route.roundTries() / (names.size() + 1);
        final String changed = changed(route);
        for (final String name : names) {
            if (name.equals(changed) || !route.isOptional(name)) {
                values.put(name, pick(candidatesFor(route, name), turn(route, name, changed), round));
            }
        }
        Names.copyConfirmed(values, changed);
        lastChanged = changed == null ? null : new AbstractMap.SimpleImmutableEntry<>(changed, values.get(changed));
        values.putAll(route.getPressed());
        return values;
    }

    // Where a field's candidates start this try: -1, for its best; in its own turn, the one after its best, or for an
    // optional field, which its own turn is the first to send, its best
    private static int turn(final Route route, final String name, final String changed) {
        if (!name.equals(changed)) {
            return -1;
        }
        return route.isOptional(name) ? 0 : 1;
    }

    // Its best, or in its own turn each candidate from the first given, a round at a time
    private static String pick(final List<String> each, final int first, final int round) {
        return each.get(first < 0 ? 0 : first + round % (each.size() - first));
    }

    // A field's candidates; for a request that deletes, removes, locks, creates, adds or the like, none the settings
    // give, so the explorer never deletes or locks out the user it logs in as, nor tries to make it again
    private List<String> candidatesFor(final Route route, final String name) {
        final List<String> each = of(name, route.getFields().get(name));
        if (Names.notForSettings(route)) {
            each.removeAll(known.values());
        }
        return each;
    }

    private List<String> of(final String field, final String given) {
        final Set<String> values = new LinkedHashSet<>();
        if (known.containsKey(field)) {
            values.add(known.get(field));
        }
        tokens.latest(field).ifPresent(values::add);
        if (!given.isEmpty()) {
            values.add(given);
        }
        values.addAll(Names.hinted(field));
        Names.alike(field).forEach(name -> values.addAll(seen.getOrDefault(name, new LinkedHashSet<>())));
        values.addAll(EDGES);
        return new ArrayList<>(values);
    }
}
