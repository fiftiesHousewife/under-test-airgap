package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.json.WrongTypes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

// The ways kept for callers: one of each set of conditions to a site, and at most 16 to each site, so a method many
// calls lead to doesn't make the summaries of everything above it grow without end. Each site with more is reported,
// as its rules may then be missed
final class KeptPaths {

    static final int MOST_PER_SITE = 16;

    private KeptPaths() {
    }

    static List<PathTo> of(final List<PathTo> paths, final Consumer<String> limitReached) {
        final Set<String> seen = new HashSet<>();
        final Map<String, Integer> perSite = new HashMap<>();
        final List<PathTo> kept = new ArrayList<>();
        for (final PathTo path : paths) {
            final String site = path.getSite().getWhere();
            final boolean fresh = seen.add(String.format(Locale.ROOT, "%s %s", site, path.getConditions()));
            if (fresh && WrongTypes.isPossible(path) && perSite.merge(site, 1, Integer::sum) <= MOST_PER_SITE) {
                kept.add(path);
            }
        }
        perSite.entrySet().stream()
                .filter(each -> each.getValue() > MOST_PER_SITE)
                .forEach(each -> limitReached.accept(String.format(
                        Locale.ROOT, "%s: %d ways, the first %d kept", each.getKey(), each.getValue(), MOST_PER_SITE)));
        return kept;
    }
}
