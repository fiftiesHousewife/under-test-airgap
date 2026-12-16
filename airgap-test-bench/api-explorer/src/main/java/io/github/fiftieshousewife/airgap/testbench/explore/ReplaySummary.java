package io.github.fiftieshousewife.airgap.testbench.explore;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

// A replay's summary: how many behaviours were sent again, how many as approved, and how each other differed
final class ReplaySummary {

    private ReplaySummary() {
    }

    static Map<String, Object> of(final List<Behaviour> approved, final List<Behaviour> answered) {
        final List<String> differed = IntStream.range(0, answered.size())
                .mapToObj(each -> answered.get(each).differenceFrom(approved.get(each)))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        final Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("replayed", answered.size());
        summary.put("as_approved", answered.size() - differed.size());
        summary.put("differed", differed);
        return summary;
    }
}
