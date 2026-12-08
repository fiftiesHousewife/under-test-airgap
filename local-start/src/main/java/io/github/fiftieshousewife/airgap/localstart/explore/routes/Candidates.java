package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

// The values the explorer gives a field, best first: the settings', a token's (see Tokens), the page's own, one its
// name suggests (a telephone's digits, an email address, a date), values the application gave under a name like it (an
// id a list returned, a user's name a link gave), then edges: made-up text and number, empty, a date, zero, a negative,
// a long text. Tries go in rounds, started again when the route gains a field: every field at its best, then each
// changed alone, so a new statement can be put down to its field; an optional field is sent only in its own turn. A
// form's button is sent pressed; a field confirming another (passwordConfirm) gets its value but in its own turn.
public final class Candidates {

    private final Map<String, String> known;
    private final Seen seen = new Seen();
    private final Lessons lessons = new Lessons();
    private final Tokens tokens;
    private final Made made = new Made();

    Candidates(final Map<String, String> known) {
        this(known, name -> Optional.empty());
    }

    public Candidates(final Map<String, String> known, final Function<String, Optional<String>> cookies) {
        this.known = new LinkedHashMap<>(known);
        this.tokens = new Tokens(cookies);
    }

    // Keeps a few values each name has in a JSON answer or the fields of the routes a page names, and its tokens; and
    // what the route sent made, if it made something (see Made)
    public void harvest(final Route sent, final Page page, final List<Route> named) {
        made.record(sent, page);
        AnsweredValues.of(page).forEach(value -> seen.offer(value.getKey(), value.getValue()));
        named.forEach(route -> route.getFields().forEach(seen::offer));
        tokens.shown(page.getUrl().toString(), named);
    }

    // How many things the response taught (see Lessons)
    public int learnedFrom(final Route route, final Page page, final Map<String, String> sent) {
        return lessons.learned(route, page, sent);
    }

    // The field the route's next try changes from its best value, with the value these give it; null for the try with
    // every field at its best. Asked before the try is counted
    public static Map.Entry<String, String> changedIn(final Route route, final Map<String, String> values) {
        final String changed = changed(route);
        return changed == null ? null : new AbstractMap.SimpleImmutableEntry<>(changed, values.get(changed));
    }

    // The field the route's next try changes from its best value; null for the try with every field at its best
    private static String changed(final Route route) {
        final List<String> names = new ArrayList<>(route.getFields().keySet());
        final int at = route.roundTries() % (names.size() + 1) - 1;
        return at < 0 ? null : names.get(at);
    }

    // Whether a GET's fields each have a value the application gave (a page's, a link's, an answer's), or its name
    // suggests: one that has none yet waits, so a page that needs a row's name, which a list page shows, gets it. A
    // form, whose empty fields are a person's to fill in, and a route the settings give values for, such as a login,
    // never wait. An operation an API document describes, of any method, waits for a value for each part of its path
    public boolean isReady(final Route route) {
        return route.getOperation() != null ? hasEachPathValue(route) : !"GET".equals(route.getMethod())
                || route.getFields().keySet().stream().anyMatch(known::containsKey)
                || route.getFields().entrySet().stream().allMatch(field -> route.isOptional(field.getKey())
                        || hasValue(field.getKey(), field.getValue()));
    }

    private boolean hasEachPathValue(final Route route) {
        return route.getFields().entrySet().stream().filter(field -> route.getOperation().isInPath(field.getKey()))
                .allMatch(field -> Made.limits(route, field.getKey())
                        ? made.has(field.getKey(), candidatesFor(route, field.getKey()).get(0))
                        : known.containsKey(field.getKey()) || hasValue(field.getKey(), field.getValue()));
    }

    private boolean hasValue(final String name, final String given) {
        return !given.isEmpty() || !FieldNames.hinted(name).isEmpty() || !seen.under(FieldNames.alike(name)).isEmpty();
    }

    public Map<String, String> forTry(final Route route) {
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
        FieldNames.copyConfirmed(values, changed);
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

    // Its best, or in its own turn each candidate from the first given, a round at a time; its best if there is none
    // from there
    static String pick(final List<String> each, final int first, final int round) {
        return first < 0 || first >= each.size() ? each.get(0) : each.get(first + round % (each.size() - first));
    }

    // A field's candidates: none empty in a path, a // HTTP clients send differently; none the settings give to delete,
    // lock, create or the like, so the explorer never deletes or locks out its own user, nor tries to make it again
    private List<String> candidatesFor(final Route route, final String name) {
        final List<String> each = of(name, route.getFields().get(name));
        if (each.size() > 1 && isInPath(route, name)) {
            each.remove("");
        }
        if (Made.limits(route, name)) {
            return made.only(name, each);
        }
        if (Words.notForSettings(route)) {
            each.removeAll(known.values());
        }
        return each;
    }

    private static boolean isInPath(final Route route, final String name) {
        return route.getOperation() != null && route.getOperation().isInPath(name);
    }

    private List<String> of(final String field, final String given) {
        final Set<String> values = new LinkedHashSet<>();
        Optional.ofNullable(known.get(field)).ifPresent(values::add);
        tokens.latest(field).ifPresent(values::add);
        values.addAll(FieldNames.patternOf(field));
        if (!given.isEmpty()) {
            values.add(given);
        }
        values.addAll(FieldNames.hinted(field));
        values.addAll(seen.under(FieldNames.alike(field)));
        values.addAll(FieldNames.EDGES);
        return lessons.valid(field, values);
    }
}
