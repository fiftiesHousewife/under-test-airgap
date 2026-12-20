package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// What a round tried: each edit with how it ended and the body it made, logged when the round is stuck
final class Tries {

    private static final Pattern SPACES = Pattern.compile("\\s+");

    private static final int MOST_SHOWN = 6;
    private static final int NEW_SITES_SHOWN = 3;
    private final Solving solving;
    private final Solve s;
    private final List<String> tried = new ArrayList<>();
    private final Map<String, Map<String, Object>> bodies = new LinkedHashMap<>();

    Tries(final Solving solving) {
        this.solving = solving;
        this.s = solving.s;
    }

    void add(final String outcome) {
        tried.add(outcome);
    }

    void scored(final String why, final String outcome, final Map<String, Object> body) {
        tried.add(why + ": " + outcome);
        bodies.put(why, body);
    }

    String joined() {
        return SPACES.matcher(String.join("; ", tried)).replaceAll(" ");
    }

    // Each edit tried, and the sites the first few bodies made fire that did not fire before
    void log() {
        final Set<String> firedBefore = s.reports.firedSites(solving.paths);
        int shown = 0;
        for (final String t : tried) {
            final String k = t.substring(0, t.lastIndexOf(": ") < 0 ? t.length() : t.indexOf(": "));
            String extra = "";
            if (bodies.containsKey(k) && shown < MOST_SHOWN) {
                extra = newSites(bodies.get(k), firedBefore);
                shown++;
            }
            s.log.add("    tried " + t + extra);
        }
    }

    // The sites a body tried makes fire that did not fire before
    private String newSites(final Map<String, Object> body, final Set<String> firedBefore) {
        final Map<String, Object> saved = s.body;
        try {
            s.body = body;
            final Set<String> now = s.reports.firedSites(solving.paths);
            now.removeAll(firedBefore);
            return now.isEmpty() ? "" : " new " + now.stream()
                    .limit(NEW_SITES_SHOWN)
                    .collect(Collectors.toList());
        } finally {
            s.body = saved;
        }
    }
}
