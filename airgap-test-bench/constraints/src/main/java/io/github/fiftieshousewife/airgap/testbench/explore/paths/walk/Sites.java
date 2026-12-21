package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.BodyPresence;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.PresentFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Codes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Constants;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

// The paths a method keeps: each with its terms made canonical, its repeated conditions dropped, none that contradicts
// itself, and none that another path to the same site already covers
final class Sites {

    private static final Map<String, String> OPPOSITE = opposites();

    final PresentFields present;
    private final MethodWalk w;
    private final Map<String, List<PathTo>> toSite = new HashMap<>();

    Sites(final MethodWalk w) {
        this.w = w;
        this.present = new PresentFields(w.flow, w.m, w.reaching::cond);
    }

    Site.SiteBuilder at(final int i) {
        return Site.builder().where(w.where(i));
    }

    void addSite(final int i, final Site.SiteBuilder builder, final Condition... more) {
        final Site site = builder.build();
        final boolean clientError = w.g.clientError(site);
        for (final List<Condition> caught : w.catching.caught(i)) {
            for (final List<Condition> conj : w.reaching.reach(i)) {
                final List<Condition> all = new ArrayList<>(caught);
                all.addAll(conj);
                all.addAll(Arrays.asList(more));
                addIf(clientError || readsBody(all), new PathTo(all, site));
            }
        }
    }

    // A site that ends a request with a server error is kept only where the body's values lead to it
    private static boolean readsBody(final List<Condition> all) {
        return all.stream().anyMatch(c -> BodyPaths.mentionsBody(c.getLeft()) || BodyPaths.mentionsBody(c.getRight()));
    }

    private void addIf(final boolean kept, final PathTo p) {
        if (kept) {
            add(p);
        }
    }

    // The callee's paths but its null uses of members present here; a member it fails without is present after it
    MethodSummary checked(final MethodSummary s, final int i, final Map<Integer, Term> actual) {
        s.getPaths()
                .stream()
                .filter(p -> p.getConditions().size() == 1)
                .map(p -> BodyPresence.absentBy(w.substitution.condition(p.getConditions().get(0), actual)))
                .filter(Objects::nonNull)
                .forEach(path -> present.presentAfter(i, path));
        final List<PathTo> kept = s.getPaths()
                .stream()
                .filter(p -> !presentHere(p, i, actual))
                .collect(Collectors.toList());
        return kept.size() == s.getPaths().size() ? s : s.toBuilder().paths(kept).build();
    }

    private boolean presentHere(final PathTo p, final int i, final Map<Integer, Term> actual) {
        return Site.NULL_USE.equals(p.getSite().getKind()) && present.isPresent(
                BodyPresence.pathOf(w.substitution.subst(p.getSite().getArguments().get(0), actual)), i);
    }

    void add(final PathTo p) {
        final List<Condition> tagged = p.getConditions()
                .stream()
                .map(c -> c.on(w.g.canon(c.getLeft()), w.g.canon(c.getRight())))
                .collect(Collectors.toList());
        if (tagged.stream().anyMatch(c -> Boolean.FALSE.equals(Constants.constant(c)))) {
            return;
        }
        final List<Condition> conds = merged(tagged);
        if (!contradicts(conds)) {
            keep(new PathTo(conds, p.getSite()));
        }
    }

    static List<Condition> merged(final List<Condition> tagged) {
        final Map<Condition, Condition> by = new LinkedHashMap<>();
        for (int k = tagged.size() - 1; k >= 0; k--) {
            final Condition c = tagged.get(k);
            final Condition seen = by.get(c);
            by.put(c, seen == null ? c : seen);
        }
        final List<Condition> conds = new ArrayList<>(by.values());
        Collections.reverse(conds);
        return conds;
    }

    static boolean contradicts(final String x, final String y) {
        return OPPOSITE.containsKey(x) && OPPOSITE.get(x).equals(y);
    }

    private static Map<String, String> opposites() {
        final Map<String, String> opposite = new HashMap<>();
        opposite.put("==", "!=");
        opposite.put("<", ">=");
        opposite.put(">", "<=");
        return opposite;
    }

    private static boolean contradicts(final List<Condition> conds) {
        return conds.stream().anyMatch(c -> conds.stream().anyMatch(d -> opposed(c, d)));
    }

    private static boolean opposed(final Condition c, final Condition d) {
        return c.getLeft().equals(d.getLeft()) && c.getRight() != null && c.getRight().equals(d.getRight())
                && contradicts(c.getOperator(), d.getOperator());
    }

    private void keep(final PathTo kept) {
        final String key = kept.getSite().getWhere() + Codes.render(kept.getSite().getCode())
                + kept.getSite().getArguments();
        final Set<Condition> mine = new HashSet<>(kept.getConditions());
        final List<PathTo> same = toSite.computeIfAbsent(key, ignoredK -> new ArrayList<>());
        if (same.stream().anyMatch(o -> mine.containsAll(o.getConditions()))) {
            return;
        }
        final List<PathTo> wider = same.stream()
                .filter(o -> o.getConditions().containsAll(mine))
                .collect(Collectors.toList());
        if (!wider.isEmpty()) {
            same.removeAll(wider);
            w.paths.removeIf(o -> wider.stream().anyMatch(x -> x == o));
        }
        same.add(kept);
        w.paths.add(kept);
    }
}
