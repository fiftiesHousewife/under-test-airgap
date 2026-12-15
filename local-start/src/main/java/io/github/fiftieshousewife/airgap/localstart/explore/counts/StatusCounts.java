package io.github.fiftieshousewife.airgap.localstart.explore.counts;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The explore bar's counts: the distinct routes tried and those with a 2xx, then the requests, by class of status, and
 * the new SQL statements, each in a column five wide, so the rows line up. A request that got no response counts as
 * none, not as a class of status.
 */
public final class StatusCounts {

    private static final List<String> CLASSES = Arrays.asList("2xx", "3xx", "4xx", "5xx", "none");

    private final Map<String, Integer> byClass = new HashMap<>();
    private final Set<String> tried = new HashSet<>();
    private final Set<String> answered = new HashSet<>();

    /**
     * @param route the route's key, METHOD /path/{id}
     * @param status its response's status, 0 if it got none
     */
    public void count(final String route, final int status) {
        byClass.merge(status == 0 ? "none" : status / 100 + "xx", 1, Integer::sum);
        tried.add(route);
        if (status / 100 == 2) {
            answered.add(route);
        }
    }

    /**
     * @param requests the requests sent so far
     * @param statements the new SQL statements they caused
     * @return the bar's row
     */
    public String row(final int requests, final int statements) {
        return String.format(Locale.ROOT, "%5d of %5d endpoints tried got a 2xx, from %5d requests:", answered.size(),
                tried.size(), requests) + CLASSES.stream()
                .map(each -> String.format(Locale.ROOT, "  %s %5d", each, byClass.getOrDefault(each, 0)))
                .collect(Collectors.joining()) + String.format(Locale.ROOT, "  %5d new SQL statements", statements);
    }
}
