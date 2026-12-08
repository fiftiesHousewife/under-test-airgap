package io.github.fiftieshousewife.airgap.localstart.explore;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

// The explore bar's counts: the requests, by class of status, and the new SQL statements, each in a column five wide,
// so the rows line up. A request that got no response counts as none, not as a class of status.
final class StatusCounts {

    private static final List<String> CLASSES = Arrays.asList("2xx", "3xx", "4xx", "5xx", "none");

    private final Map<String, Integer> byClass = new HashMap<>();

    void count(final int status) {
        byClass.merge(status == 0 ? "none" : status / 100 + "xx", 1, Integer::sum);
    }

    String row(final int requests, final int statements) {
        return String.format(Locale.ROOT, "%5d HTTP requests:", requests) + CLASSES.stream()
                .map(each -> String.format(Locale.ROOT, "  %s %5d", each, byClass.getOrDefault(each, 0)))
                .collect(Collectors.joining()) + String.format(Locale.ROOT, "  %5d new SQL statements", statements);
    }
}
