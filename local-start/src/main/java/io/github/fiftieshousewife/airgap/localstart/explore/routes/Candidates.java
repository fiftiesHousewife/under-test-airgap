package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

// A field's values, best first: the settings', a token's (see Tokens), those a 400 offered it (see Corrections), the
// page's own or else the first the application gave under a name like it; then its markers (see UniqueValueMarkers), so
// the try that changes it alone is a marker probe; then the application's other values and fillers for its type. A path
// part waits for a value the settings or the application gave (see isReady). Tries go in rounds, started again when the
// route gains a field: every field at its best, then each changed alone, so a new statement can be put down to its
// field. A form's button is pressed; its password inputs are sent one value.
public final class Candidates {

    private final Map<String, String> known;
    private final Seen seen = new Seen();
    private final Corrections corrections;
    private final Tokens tokens;
    private final Made made = new Made();
    private final UniqueValueMarkers markers = new UniqueValueMarkers();

    Candidates(final Map<String, String> known) {
        this(known, name -> Optional.empty());
    }

    public Candidates(final Map<String, String> known, final Function<String, Optional<String>> cookies) {
        this.known = new LinkedHashMap<>(known);
        this.corrections = new Corrections(this.known);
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

    // How many corrections the response made that none made before (see Corrections)
    public int correctionsIn(final Route route, final Page page, final Map<String, String> sent) {
        return corrections.newIn(route, page, sent);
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
                .allMatch(field -> hasPathValue(route, field.getKey()));
    }

    // A value the explorer made, for one that destroys; else one the settings, the document, a page or a response gave
    private boolean hasPathValue(final Route route, final String name) {
        final List<String> each = candidatesFor(route, name);
        if (Made.limits(route, name)) {
            return made.has(name, each.get(0));
        }
        return each.stream().anyMatch(value -> !UniqueValueMarkers.isMarker(value))
                && (known.containsKey(name) || hasValue(name, route.getFields().getOrDefault(name, "")));
    }

    private boolean hasValue(final String name, final String given) {
        return !given.isEmpty() || !seen.under(FieldNames.alike(name)).isEmpty();
    }

    public Map<String, String> forTry(final Route route) {
        final Map<String, String> values = new LinkedHashMap<>();
        final List<String> names = new ArrayList<>(route.getFields().keySet());
        // A round's first try has every field at its best, so one failed for a passing reason is tried again
        final int round = route.roundTries() / (names.size() + 1);
        final String changed = Turns.changed(route);
        for (final String name : names) {
            if (name.equals(changed) || !route.isOptional(name)) {
                values.put(name, Turns.pick(candidatesFor(route, name), Turns.turn(route, name, changed), round));
            }
        }
        FieldNames.paired(values, route, changed);
        values.putAll(route.getPressed());
        return values;
    }

    // A field's candidates: none empty in a path, a // HTTP clients send differently; none the settings give to delete,
    // lock, create or the like, so the explorer never deletes or locks out its own user, nor tries to make it again
    private List<String> candidatesFor(final Route route, final String name) {
        final List<String> each = of(route, name);
        if (Made.limits(route, name)) {
            return made.only(name, each);
        }
        if (Words.notForSettings(route)) {
            each.removeAll(known.values());
        }
        return each.isEmpty() && !isInPath(route, name) ? fillers(route, name) : each;
    }

    private List<String> fillers(final Route route, final String name) {
        final List<String> fillers = new ArrayList<>(FieldNames.markersOf(route, name, markers));
        fillers.addAll(FieldNames.fillersFor(FieldNames.typeOf(route, name)));
        return fillers;
    }

    private static boolean isInPath(final Route route, final String name) {
        return route.getOperation() != null && route.getOperation().isInPath(name);
    }

    private List<String> of(final Route route, final String field) {
        final String given = route.getFields().get(field);
        final Set<String> values = new LinkedHashSet<>();
        FieldNames.setFor(known, field).ifPresent(values::add);
        tokens.latest(field).ifPresent(values::add);
        values.addAll(corrections.offeredTo(route, field));
        if (isInPath(route, field)) {
            final Set<String> path = inPath(values, field, given);
            FieldNames.markersOf(route, field, markers).stream().filter(FieldNames::isWhole).findFirst()
                    .ifPresent(path::add);
            return corrections.valid(route, field, path);
        }
        final List<String> alike = new ArrayList<>(seen.under(FieldNames.alike(field)));
        values.add(!given.isEmpty() || alike.isEmpty() ? given : alike.get(0));
        values.remove("");
        values.addAll(FieldNames.markersOf(route, field, markers));
        values.addAll(alike);
        values.addAll(FieldNames.fillersFor(FieldNames.typeOf(route, field)));
        return corrections.valid(route, field, values);
    }

    // A path part's values: those given so far, else the application's under a name like it, else its page's own
    private Set<String> inPath(final Set<String> values, final String field, final String given) {
        values.addAll(seen.under(FieldNames.alike(field)));
        if (values.isEmpty()) {
            values.add(given.isEmpty() ? FieldNames.FILLERS.get(1) : given);
        }
        return values;
    }
}
