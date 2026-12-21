package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// The rows a body refers to: each field passed as it is to a repository's find whose row, missing, makes a site fire,
// on a path whose other conditions may hold for the body; with the state the sites' conditions need the row found in
public final class Prerequisites {

    private final DbRows rows;
    private final Predicate<Condition> mayHold;
    private final RowStates states;
    private final Map<Condition, Boolean> readsBody = new IdentityHashMap<>();
    private final Map<Condition, Boolean> onRows = new IdentityHashMap<>();
    private final Map<Condition, Boolean> held = new IdentityHashMap<>();

    /**
     * @param rows the stand-in database's rows, read through the application's mapping
     * @param mayHold whether a condition on the body may hold for the body chosen
     */
    public Prerequisites(final DbRows rows, final Predicate<Condition> mayHold) {
        this.rows = rows;
        this.mayHold = mayHold;
        this.states = new RowStates(this);
    }

    DbRows dbRows() {
        return rows;
    }

    /**
     * @param paths the paths to the handler's error sites
     * @param body the body chosen
     * @return each row the body refers to, with the state it must be in
     */
    public List<Prerequisite> of(final List<PathTo> paths, final Map<String, Object> body) {
        return lookups(paths).values()
                .stream()
                .filter(l -> body.containsKey(l.field))
                .map(l -> states.of(paths, l))
                .collect(Collectors.toList());
    }

    /**
     * @param paths the paths to the handler's error sites
     * @param body the body the solve starts from
     * @return the rows of the fields the body must send, for the solve to take as made in the state they need
     */
    public MadeRows made(final List<PathTo> paths, final Map<String, Object> body) {
        final Map<String, String> required = new LinkedHashMap<>();
        paths.forEach(p -> {
            final String f = needed(p, body);
            if (f != null) {
                required.putIfAbsent(f, p.getSite().getWhere());
            }
        });
        final List<Lookup> made = lookups(paths).values()
                .stream()
                .filter(l -> body.containsKey(l.field) && required.containsKey(l.field))
                .map(l -> l.sentFor(required.get(l.field)))
                .collect(Collectors.toList());
        final Set<Condition> wrongState = Collections.newSetFromMap(new IdentityHashMap<>());
        made.forEach(l -> wrongState.addAll(states.conditions(paths, l)));
        return new MadeRows(rows, made, wrongState);
    }

    // The field a path's site needs the body to send: where some of its conditions are fields left out, none depends
    // on a row, and those on the body may hold, the first of those fields the body sends, as any one of them keeps the
    // site from firing. A path that also depends on a row is a branch, and its field may be left out, as may a field
    // the path also needs sent, as leaving it out keeps the site from firing too
    private String needed(final PathTo p, final Map<String, Object> body) {
        final Set<String> sent = p.getConditions()
                .stream()
                .map(SentFields::of)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        final Set<String> leftOut = p.getConditions()
                .stream()
                .map(RowTerms::requiredField)
                .filter(f -> f != null && !sent.contains(f))
                .collect(Collectors.toSet());
        if (leftOut.isEmpty() || !othersMayHold(p)) {
            return null;
        }
        return body.keySet()
                .stream()
                .filter(leftOut::contains)
                .findFirst()
                .orElse(null);
    }

    private boolean othersMayHold(final PathTo p) {
        return p.getConditions()
                .stream()
                .filter(c -> RowTerms.requiredField(c) == null)
                .allMatch(c -> RowTerms.missingRow(c) == null
                        && !onRows.computeIfAbsent(c, rows::isOnRows)
                        && (!readsBody.computeIfAbsent(c, RowTerms::isOnBody)
                                || held.computeIfAbsent(c, mayHold::test)));
    }

    // Whether the path's conditions other than this one, and other than those on rows, may all hold for the body
    boolean othersMayHold(final PathTo p, final Condition c) {
        return p.getConditions()
                .stream()
                .filter(o -> o != c && readsBody.computeIfAbsent(o, RowTerms::isOnBody)
                        && !onRows.computeIfAbsent(o, rows::isOnRows))
                .allMatch(o -> held.computeIfAbsent(o, mayHold::test));
    }

    // Each field passed as it is to a find whose row, missing, makes a site fire, with the first such find
    private Map<String, Lookup> lookups(final List<PathTo> paths) {
        return paths.stream()
                .flatMap(p -> p.getConditions()
                        .stream()
                        .filter(c -> RowTerms.missingRow(c) != null && othersMayHold(p, c)))
                .map(RowTerms::missingRow)
                .flatMap(Terms::within)
                .filter(CallTo.class::isInstance)
                .map(CallTo.class::cast)
                .flatMap(this::lookups)
                .collect(Collectors.toMap(l -> l.field, l -> l, (first, ignoredLater) -> first, LinkedHashMap::new));
    }

    private Stream<Lookup> lookups(final CallTo c) {
        final String entity = rows.entities.entityOf(c.getOwner());
        if (entity == null || rows.entities.table(entity) == null) {
            return Stream.empty();
        }
        return c.getArguments()
                .stream()
                .map(RowTerms::asSent)
                .filter(Objects::nonNull)
                .distinct()
                .map(f -> new Lookup(f, entity));
    }
}
