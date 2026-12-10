package io.github.fiftieshousewife.airgap.localstart.explore.record;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The statements that ran in the lines a request gained, and the thread each ran on, as its ran and values lines hold
 * it. The request's own thread is the one that ran the most of them; a statement that ran only on another thread, such
 * as an application's background event handler writing after the response, belongs to background work, not to the
 * request. A statement whose thread the record doesn't hold counts as the request's.
 */
public final class RanStatements {

    private static final Pattern RAN = Pattern.compile("\"line\":\"ran\",\"id\":\"([^\"]+)\"");
    private static final Pattern THREAD = Pattern.compile(
            "\"line\":\"(?:ran|values)\",\"id\":\"([^\"]+)\".*?\"thread\":\"((?:[^\"\\\\]|\\\\.)*)\"");

    private final Set<String> ids = new LinkedHashSet<>();
    private final Map<String, Set<String>> threadsOf = new HashMap<>();
    private final Map<String, Integer> runsOn = new HashMap<>();

    /** @param line a line of the SQL record */
    public void read(final String line) {
        final Matcher ran = RAN.matcher(line);
        if (ran.find()) {
            ids.add(ran.group(1));
        }
        final Matcher thread = THREAD.matcher(line);
        if (thread.find()) {
            threadsOf.computeIfAbsent(thread.group(1), id -> new LinkedHashSet<>()).add(thread.group(2));
            runsOn.merge(thread.group(2), 1, Integer::sum);
        }
    }

    /** @return the ids of the statements that ran on the request's thread, or on a thread the record doesn't hold */
    public List<String> ofTheRequest() {
        final String own = runsOn.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey)
                .orElse(null);
        return ids.stream().filter(id -> own == null || !threadsOf.containsKey(id)
                || threadsOf.get(id).contains(own)).collect(Collectors.toList());
    }
}
