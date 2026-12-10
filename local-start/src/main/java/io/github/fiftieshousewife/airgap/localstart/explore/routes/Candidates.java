package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SqlFacts;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

// A field's values, best first: the settings'; those rows hold in the columns it was looked up by (see
// EndpointSqlMapping); a token's (see Tokens); those a 400 offered it (see Corrections); the page's own or else the
// first the application gave under a name like it; then its markers (see UniqueValueMarkers), so the try that changes
// it alone is a marker probe; then the application's other values and fillers for its type. A path part waits for a
// value (see isReady). Tries go in rounds, started again when the route gains a field: every field at its best, then
// each changed alone, so a new statement can be put down to its field. A form's button is pressed; its password
// inputs are sent one value.
public final class Candidates {

    private final Map<String, String> known;
    private final Seen seen = new Seen();
    private final Corrections corrections;
    private final Tokens tokens;
    private final Made made = new Made();
    private final UniqueValueMarkers markers = new UniqueValueMarkers();
    private final SqlFacts rows;
    private final Map<String, Integer> ownTurns = new HashMap<>();

    Candidates(final Map<String, String> known) {
        this(known, name -> Optional.empty(), (endpoint, field) -> Optional.empty());
    }

    public Candidates(final Map<String, String> known, final Function<String, Optional<String>> cookies,
            final SqlFacts rows) {
        this.known = new LinkedHashMap<>(known);
        this.rows = rows;
        this.corrections = new Corrections(this.known, rows);
        this.tokens = new Tokens(cookies);
    }

    // Keeps a few values each name has in a JSON response or a page's routes, its tokens, and what it made (see Made)
    public void harvest(final Route sent, final Page page, final List<Route> named) {
        made.record(sent, page, rows.lastGenerated());
        AnsweredValues.of(page, rows.lastGenerated()).forEach(value -> seen.offer(value.getKey(), value.getValue()));
        named.forEach(route -> route.getFields().forEach(seen::offer));
        tokens.shown(page.getUrl().toString(), named);
    }

    // How many corrections the response made that none made before (see Corrections), a delete's included (see Made)
    public int correctionsIn(final Route route, final Page page, final Map<String, String> sent) {
        return made.answered(route, page, sent) + corrections.newIn(route, page, sent);
    }

    // Whether a GET's fields each have a value the application gave, or its name suggests, so a page that needs a row's
    // name, which a list page shows, gets it. A form, and a route the settings give values for, such as a login, never
    // wait. An operation an API document describes, of any method, waits for a value for each part of its path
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

    // A value the explorer made, for one that destroys; else a value a row holds in the column it was looked up by;
    // else one the settings, the document, a page or a response gave
    private boolean hasPathValue(final Route route, final String name) {
        final List<String> each = candidatesFor(route, name);
        if (Made.limits(route, name)) {
            return made.has(route, name, each.get(0));
        }
        return rows.apply(route.key(), name).filter(held -> !held.isEmpty()).isPresent()
                || hasGivenValue(route, name, each);
    }

    private boolean hasGivenValue(final Route route, final String name, final List<String> each) {
        return each.stream().anyMatch(value -> !UniqueValueMarkers.isMarker(value))
                && (known.containsKey(name) || hasValue(name, route.getFields().getOrDefault(name, "")));
    }

    private boolean hasValue(final String name, final String given) {
        return !given.isEmpty() || !seen.under(FieldNames.alike(name)).isEmpty();
    }

    public Map<String, String> forTry(final Route route) {
        final Map<String, String> values = new LinkedHashMap<>();
        final List<String> names = new ArrayList<>(route.getFields().keySet());
        final String changed = Turns.changed(route);
        final int turns = changed == null ? 0 : ownTurns.merge(route.key() + " " + changed, 1, Integer::sum) - 1;
        for (final String name : names) {
            if (corrections.sends(route, name, changed)) {
                values.put(name, Turns.pick(candidatesFor(route, name), Turns.turn(route, name, changed), turns));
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
            return made.only(route, name, each);
        }
        if (Words.notForSettings(route)) {
            each.removeAll(known.values());
        }
        return each.isEmpty() && !FieldNames.isInPath(route, name) ? FieldNames.markersThenFillers(route, name, markers)
                : each;
    }

    private List<String> of(final Route route, final String field) {
        final String given = route.getFields().get(field);
        final Set<String> values = firstFor(route, field);
        if (FieldNames.isInPath(route, field)) {
            final Set<String> path = seen.inPath(values, field, given);
            FieldNames.markersOf(route, field, markers).stream().filter(FieldNames::isWhole).findFirst()
                    .ifPresent(path::add);
            return corrections.valid(route, field, FieldNames.fitting(route, field, path));
        }
        final List<String> alike = new ArrayList<>(seen.under(FieldNames.alike(field)));
        values.add(!given.isEmpty() || alike.isEmpty() ? given : alike.get(0));
        values.remove("");
        values.addAll(FieldNames.markersOf(route, field, markers));
        values.addAll(alike);
        values.addAll(FieldNames.fillersFor(FieldNames.typeOf(route, field)));
        return corrections.valid(route, field, FieldNames.fitting(route, field, values));
    }

    // The settings' value, the ids made in a path part's collection, those in rows, a token's, and those a 400 offered
    private Set<String> firstFor(final Route route, final String field) {
        final Set<String> values = new LinkedHashSet<>();
        FieldNames.setFor(known, field).ifPresent(values::add);
        values.addAll(made.inCollection(route, field));
        rows.apply(route.key(), field).ifPresent(values::addAll);
        tokens.latest(field).ifPresent(values::add);
        values.addAll(corrections.offeredTo(route, field));
        return values;
    }
}
