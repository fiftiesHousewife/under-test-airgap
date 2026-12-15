package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SqlFacts;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck.OptionalCheck;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

// A field's values, best first: the settings'; those rows hold in its lookup's columns (EndpointSqlMapping); a token's;
// those a 400 offered or the document allows; the page's own or one given under a name like it; its markers
// (UniqueValueMarkers), so its own try is a marker probe; fillers for its type. A path part waits for a value
// (isReady). Tries go in rounds, restarted when the route gains a field: each field at its best, then each changed
// alone (see Turns). A form's button is pressed; its password inputs get one value.
public final class Candidates {

    private final Map<String, String> known;
    private final Seen seen = new Seen();
    private final Corrections corrections;
    private final Tokens tokens;
    private final Made made = new Made();
    private final UniqueValueMarkers markers = new UniqueValueMarkers();
    private final SqlFacts rows;
    private final Map<String, Integer> ownTurns = new HashMap<>();

    public Candidates(final Map<String, String> known, final Function<String, Optional<String>> cookies,
            final SqlFacts rows) {
        this.known = new LinkedHashMap<>(known);
        this.rows = rows;
        this.corrections = new Corrections(this.known, rows);
        this.tokens = new Tokens(cookies);
    }

    public void harvest(final Route sent, final Page page, final List<Route> named) {
        final Set<String> generated = rows.last().getGenerated();
        made.record(sent, page, generated).forEach(corrections::rowMade);
        seen.answered(AnsweredValues.of(page, generated), AnsweredValues.numbersIn(page));
        named.forEach(route -> route.getFields().forEach(seen::offer));
        tokens.shown(page.getUrl().toString(), named);
    }

    public boolean isChopping(final String route) {
        return corrections.isChopping(route);
    }

    // How many corrections the response made that none made before (see Corrections, Made); the route's OptionalCheck
    public int correctionsIn(final Route route, final Page page, final Map<String, String> sent) {
        route.getCheck().after(page.answer().withUniqueKeyBroken(rows.last().isUniqueKeyBroken()), sent,
                OptionalCheck.named(route.getOperation(), route.getRequired()));
        return made.answered(route, page, sent) + corrections.newIn(route, page, sent);
    }

    // Whether it can be sent: an operation once its path has values; a form, a settings' route or any but a GET at
    // once; a GET once each field has a value the application gave or its name suggests, as a list page's row name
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

    // A value the explorer made, for one that destroys; else one a row holds in its lookup's column; else one given
    private boolean hasPathValue(final Route route, final String name) {
        final List<String> each = candidatesFor(route, name);
        return Made.limits(route, name) ? made.has(route, name, each.get(0))
                : rows.apply(route.key(), name).filter(held -> !held.isEmpty()).isPresent()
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
        final Optional<Map<String, String>> check = route.getCheck().take();
        if (check.isPresent()) {
            return check.get();
        }
        final Map<String, String> values = new LinkedHashMap<>();
        final List<String> names = new ArrayList<>(route.getFields().keySet());
        final String changed = corrections.isChopping(route.key()) ? null : Turns.changed(route);
        final int turns = changed == null ? 0 : ownTurns.merge(route.key() + " " + changed, 1, Integer::sum) - 1;
        names.stream()
                .filter(name -> corrections.sends(route, name, changed))
                .forEach(name -> values.put(name, Turns.pick(candidatesFor(route, name),
                        Turns.turn(route, name, changed), turns)));
        FieldNames.paired(made.withParents(route, values, changed), route, changed);
        values.putAll(route.getPressed());
        return values;
    }

    // A field's candidates: none empty in a path; none the settings give to delete, lock or create, as its own user's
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
        final String type = FieldNames.typeOf(route, field);
        final List<String> alike = new ArrayList<>(seen.under(FieldNames.alike(field), type));
        values.add(!given.isEmpty() || alike.isEmpty() ? given : alike.get(0));
        values.remove("");
        values.addAll(FieldNames.markersOf(route, field, markers));
        values.addAll(alike);
        values.addAll(FieldNames.fillersFor(type));
        return corrections.valid(route, field, FieldNames.fitting(route, field, values));
    }

    // The settings' value, ids made in a path part's collection, those in rows, a token's, a 400's, the document's
    private Set<String> firstFor(final Route route, final String field) {
        final Set<String> values = new LinkedHashSet<>();
        FieldNames.setFor(known, field).ifPresent(values::add);
        values.addAll(made.inCollection(route, field));
        rows.apply(route.key(), field).ifPresent(values::addAll);
        tokens.latest(field).ifPresent(values::add);
        values.addAll(FieldNames.allowed(route, field, corrections.offeredTo(route, field)));
        return values;
    }
}
