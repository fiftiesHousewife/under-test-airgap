package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import java.util.ArrayList;
import java.util.List;

/** The ways to a site of a method's own, each holding, in a catch block, that one call in the try block threw. */
public final class OwnSites {

    private OwnSites() {
    }

    /**
     * @param conditions the method's conditions
     * @param site one of its own sites
     * @return each way to the site
     */
    public static List<PathTo> waysTo(final MethodConditions conditions, final Site site) {
        final List<Condition> threw = Caught.of(conditions, site.getAt());
        final List<PathTo> ways = new ArrayList<>();
        for (final List<Condition> way : conditions.of(site.getAt())) {
            if (threw.isEmpty()) {
                ways.add(new PathTo(way, site));
            }
            threw.forEach(call -> ways.add(new PathTo(withFirst(call, way), site)));
        }
        return ways;
    }

    private static List<Condition> withFirst(final Condition first, final List<Condition> rest) {
        final List<Condition> all = new ArrayList<>();
        all.add(first);
        all.addAll(rest);
        return all;
    }
}
