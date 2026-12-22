package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

// The reads of the request's body as a JSON type, each a site reached when the value is of another type
final class TypedReads {

    private final MethodWalk w;
    private final Map<Integer, Map.Entry<String, Term>> reads = new TreeMap<>();

    TypedReads(final MethodWalk w) {
        this.w = w;
    }

    void add(final int at, final String type, final Term read) {
        reads.putIfAbsent(at, new SimpleImmutableEntry<>(type, read));
    }

    void addSites() {
        if (w.g.summaries.readingPaths) {
            reads.forEach(this::addSite);
        }
    }

    private void addSite(final int at, final Map.Entry<String, Term> typed) {
        final Term read = typed.getValue();
        final Site site = Site.builder()
                .where(w.where(at))
                .place(w.place(at))
                .kind("wrong type")
                .code(new Const("type." + typed.getKey()))
                .arguments(Collections.singletonList(read))
                .build();
        for (final List<Condition> conj : w.reaching.reach(at)) {
            final List<Condition> all = new ArrayList<>(conj);
            all.add(new Condition("not " + typed.getKey(), read, null));
            w.sites.add(new PathTo(all, site));
        }
    }
}
