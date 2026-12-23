package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

// The lines NearEdits logs beside the requests: each route it read a failure's gates from, with how many gates it
// passed, how many the body or the request's record decided, the methods holding the most of those undecided and the
// first of their conditions, and the last gates passed;
// and each gate it chose, with its condition, cut short, and the edits it offered
final class GateLog {

    private static final int LONGEST = 300;
    private static final int MOST_METHODS = 8;
    private static final int MOST_SHOWN = 400;
    private static final int MOST_LAST = 40;
    private final Consumer<Map<String, Object>> log;

    GateLog(final Consumer<Map<String, Object>> log) {
        this.log = log;
    }

    Route route(final String id, final Route route) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("route_for", id);
        line.put("gates", route.getGates().size());
        line.put("decided", route.getGates().stream().filter(Passed::isDecided).count());
        line.put("undecided_in", undecidedIn(route));
        line.put("undecided", undecided(route));
        line.put("last", last(route));
        log.accept(line);
        return route;
    }

    List<Map.Entry<String, Map<String, Object>>> gate(final String id, final Condition c,
            final List<Map.Entry<String, Map<String, Object>>> edits) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("gate_for", id);
        line.put("condition", shown(c));
        line.put("edits", edits.stream().map(Map.Entry::getKey).collect(Collectors.toList()));
        log.accept(line);
        return edits;
    }

    private static List<String> undecided(final Route route) {
        return route.getGates()
                .stream()
                .filter(p -> !p.isDecided())
                .map(p -> String.format(Locale.ROOT, "%s %s", p.getMethod().getName(), shown(p.getInHandler())))
                .distinct()
                .limit(MOST_SHOWN)
                .collect(Collectors.toList());
    }

    // The last gates passed before the throw, each with its method, whether it was decided, and its condition
    private static List<String> last(final Route route) {
        final List<Passed> gates = route.getGates();
        return gates.subList(Math.max(0, gates.size() - MOST_LAST), gates.size())
                .stream()
                .map(p -> String.format(Locale.ROOT, "%s %s %s", p.getMethod().getName(), p.isDecided() ? "decided"
                        : "undecided", shown(p.getInHandler())))
                .collect(Collectors.toList());
    }

    private static String shown(final Condition c) {
        final String shown = String.valueOf(c);
        return shown.length() > LONGEST ? shown.substring(0, LONGEST) : shown;
    }

    private static Map<String, Long> undecidedIn(final Route route) {
        final Map<String, Long> counts = route.getGates()
                .stream()
                .filter(p -> !p.isDecided())
                .collect(Collectors.groupingBy(p -> p.getMethod().getOwner() + "." + p.getMethod().getName(),
                        Collectors.counting()));
        return counts.entrySet()
                .stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(MOST_METHODS)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (first, ignoredSecond) -> first,
                        LinkedHashMap::new));
    }
}
