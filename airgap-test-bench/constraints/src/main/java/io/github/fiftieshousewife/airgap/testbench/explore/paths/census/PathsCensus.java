package io.github.fiftieshousewife.airgap.testbench.explore.paths.census;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdict;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdicts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds.ConditionKinds;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * How many ways a handler has to its error sites, how many sites, how many conditions of each kind, and for one body
 * how many ways fire, are clear and are undecided, the undecided by cause: the measure of what the analysis decides
 * before the first request.
 */
public final class PathsCensus {

    private PathsCensus() {
    }

    /**
     * @param paths a handler's ways to its error sites
     * @param verdicts what each way does for one body
     * @return the counts, by name, as JSON writes them
     */
    public static Map<String, Object> of(final List<PathTo> paths, final Verdicts verdicts) {
        final Map<String, Object> census = new LinkedHashMap<>();
        census.put("paths", paths.size());
        census.put("sites", paths.stream().map(path -> path.getSite().toString()).distinct().count());
        census.put("conditions", conditionKinds(paths));
        final Map<String, Long> verdictCounts = new TreeMap<>();
        final Map<String, Long> causes = new TreeMap<>();
        for (final PathTo path : paths) {
            final Verdict verdict = verdicts.of(path);
            verdictCounts.merge(words(verdict.name()), 1L, Long::sum);
            verdicts.causeOf(path).ifPresent(cause -> causes.merge(words(cause.name()), 1L, Long::sum));
        }
        census.put("verdicts", verdictCounts);
        census.put("undecided", causes);
        return census;
    }

    private static Map<String, Long> conditionKinds(final List<PathTo> paths) {
        final Map<String, Long> kinds = new TreeMap<>();
        paths.forEach(path -> path.getConditions().forEach(condition -> kinds.merge(
                words(ConditionKinds.of(condition).name()), 1L, Long::sum)));
        return kinds;
    }

    private static String words(final String name) {
        return name.toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
