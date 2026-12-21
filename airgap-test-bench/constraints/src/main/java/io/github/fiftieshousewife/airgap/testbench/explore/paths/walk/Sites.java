package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.BodyPresence;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.PresentFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Codes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Constants;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Contradictions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

// The paths a method keeps: each with its terms made canonical, its repeated conditions dropped, none that contradicts
// itself, and none that another path to the same site already covers
final class Sites {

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
        final Site site = withCatch(i, builder.build());
        final boolean keptAlways = Site.ROW_SAVED.equals(site.getKind()) || w.g.clientError(site);
        for (final List<Condition> caught : w.catching.caught(i)) {
            for (final List<Condition> conj : w.reaching.reach(i)) {
                final List<Condition> all = new ArrayList<>(caught);
                all.addAll(conj);
                all.addAll(Arrays.asList(more));
                addIf(keptAlways || readsBody(all), new PathTo(all, site));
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
                .map(p -> withCatch(i, p))
                .collect(Collectors.toList());
        return kept.equals(s.getPaths()) ? s : s.toBuilder().paths(kept).build();
    }

    private PathTo withCatch(final int i, final PathTo p) {
        final Site site = withCatch(i, p.getSite());
        return site == p.getSite() ? p : new PathTo(p.getConditions(), site);
    }

    private Site withCatch(final int i, final Site site) {
        return Site.ROW_SAVED.equals(site.getKind()) ? w.catching.rethrown(i, site) : site;
    }

    // A null use of a value every way here checked present
    private boolean presentHere(final PathTo p, final int i, final Map<Integer, Term> actual) {
        return Site.NULL_USE.equals(p.getSite().getKind()) && present.isPresent(
                BodyPresence.keyOf(w.substitution.subst(p.getSite().getArguments().get(0), actual)), i);
    }

    // A null use of a value that here can't be absent, such as a list the code made
    private boolean cannotBeNull(final PathTo p) {
        return Site.NULL_USE.equals(p.getSite().getKind()) && !mayBeAbsent(p.getSite().getArguments().get(0));
    }

    // A member the body may lack, or, below the handler, a parameter of this method other than this
    boolean mayBeAbsent(final Term value) {
        return BodyPresence.mayBeAbsent(value) || w.depth > 0 && (isParameter(value) || isReadOfParameter(value));
    }

    // A map's get on a parameter, which is a member of the body where the caller passes a JSON object's map view
    private boolean isReadOfParameter(final Term value) {
        return value instanceof CallTo && "java/util/Map".equals(((CallTo) value).getOwner())
                && "get".equals(((CallTo) value).getName()) && isParameter(((CallTo) value).getReceiver());
    }

    private boolean isParameter(final Term value) {
        return value instanceof Param && (w.isStatic() || ((Param) value).getSlot() != 0);
    }

    void add(final PathTo p) {
        if (cannotBeNull(p)) {
            return;
        }
        final List<Condition> tagged = p.getConditions()
                .stream()
                .map(c -> c.on(w.g.canon(c.getLeft()), w.g.canon(c.getRight())))
                .collect(Collectors.toList());
        if (tagged.stream().anyMatch(c -> Boolean.FALSE.equals(Constants.constant(c)))) {
            return;
        }
        final List<Condition> conds = Contradictions.merged(tagged);
        if (!Contradictions.contradicts(conds)) {
            keep(new PathTo(conds, p.getSite()));
        }
    }

    private void keep(final PathTo kept) {
        final String key = kept.getSite().getWhere() + Codes.render(kept.getSite().getCode())
                + kept.getSite().getArguments() + kept.getSite().getRethrownAs();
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
