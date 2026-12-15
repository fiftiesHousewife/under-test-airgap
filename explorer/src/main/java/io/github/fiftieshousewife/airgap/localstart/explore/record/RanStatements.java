package io.github.fiftieshousewife.airgap.localstart.explore.record;

import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The statements that ran in the lines a request gained, and the thread each ran on, as its ran and values lines hold
 * it. Where the agent marks a ran line as run while serving an HTTP request, that thread is the request's own. A
 * statement that ran only on a thread other than the request's own belongs to background work, such as an application's
 * event handler writing after the response, not to the request. The request's own thread is the one that ran the most
 * statements, leaving out the background threads of the request before, whose work can run on into this request's
 * lines. A statement whose thread the record doesn't hold counts as the request's. Once the agent has marked an earlier
 * request's statements, a request with none marked ran none of its own on a thread the record holds, as one that only
 * computes does while a scheduled job runs.
 */
public final class RanStatements {

    private static final Pattern RAN = Pattern.compile("\"line\":\"ran\",\"id\":\"([^\"]+)\"");
    private static final Pattern THREAD = Pattern.compile(
            "\"line\":\"(?:ran|values)\",\"id\":\"([^\"]+)\".*?\"thread\":\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final String SERVING = "\"request\":true";

    private final Set<String> ids = new LinkedHashSet<>();
    private final Map<String, Set<String>> threadsOf = new HashMap<>();
    private final Map<String, Integer> runsOn = new HashMap<>();
    private final Set<String> serving = new HashSet<>();
    private final Set<String> stillRunning;
    private final boolean marking;

    /** Reads the lines of the first request. */
    public RanStatements() {
        this(Collections.emptySet(), false);
    }

    private RanStatements(final Set<String> stillRunning, final boolean marking) {
        this.stillRunning = stillRunning;
        this.marking = marking;
    }

    /** @return a reader for the next request's lines, which leaves out this request's background threads */
    public RanStatements next() {
        final String own = ownThread();
        return new RanStatements(runsOn.keySet().stream().filter(thread -> !thread.equals(own))
                .collect(Collectors.toSet()), marking || !serving.isEmpty());
    }

    /** @param line a line of the SQL record */
    public void read(final String line) {
        final Matcher ran = RAN.matcher(line);
        if (ran.find()) {
            ids.add(ran.group(1));
        }
        final Matcher thread = THREAD.matcher(line);
        if (thread.find()) {
            threadsOf.computeIfAbsent(thread.group(1), ignoredId -> new LinkedHashSet<>()).add(thread.group(2));
            runsOn.merge(thread.group(2), 1, Integer::sum);
            if (line.contains(SERVING)) {
                serving.add(thread.group(2));
            }
        }
    }

    /** @return the ids of the statements that ran on the request's thread, or on a thread the record doesn't hold */
    public List<String> ofTheRequest() {
        if (marking && serving.isEmpty()) {
            return ids.stream().filter(id -> !threadsOf.containsKey(id)).collect(Collectors.toList());
        }
        final String own = ownThread();
        return ids.stream().filter(id -> own == null || !threadsOf.containsKey(id)
                || threadsOf.get(id).contains(own)).collect(Collectors.toList());
    }

    // The thread the agent marked as serving the request, if it did; else the one that ran the most statements, of
    // those not still running from the request before
    private String ownThread() {
        if (!serving.isEmpty()) {
            return serving.stream().max(Comparator.comparingInt(thread -> runsOn.getOrDefault(thread, 0)))
                    .orElse(null);
        }
        final Map<String, Integer> candidates = runsOn.keySet().stream().allMatch(stillRunning::contains) ? runsOn
                : runsOn.entrySet().stream().filter(each -> !stillRunning.contains(each.getKey()))
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        return candidates.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }
}
