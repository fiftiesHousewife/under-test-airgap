package io.github.fiftieshousewife.airgap.localstart.explore.prerequisites;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The creates the explorer sends first, read from the prerequisite map an earlier run wrote: each endpoint named as the
 * maker of a table another endpoint waited on. A maker further down a chain, whose rows other makers need, ranks
 * above them; of makers equally far down, the one more endpoints wait on. A maker's own prerequisites are the makers
 * of the rows its own chain needs, if it waited itself; else of the rows the chains through it need below its table.
 * Its own chain shows what it needs: a chain through it may hold a row only some of its requests need.
 */
public final class MakersFirst {

    private static final int MOST_WAITING = 999;
    private final Map<String, Integer> depth = new HashMap<>();
    private final Map<String, Set<String>> waiting = new HashMap<>();
    private final Map<String, Set<String>> needs = new HashMap<>();
    private final Map<String, Set<String>> ownNeeds = new HashMap<>();
    private List<String> targets = Collections.emptyList();
    private Set<String> sent;

    private MakersFirst() {
    }

    /** @return no makers, for a run with no earlier map */
    public static MakersFirst none() {
        return new MakersFirst();
    }

    /**
     * @param neighbour a file in the loop's folder, such as the routes the agent recorded; null where there is none
     * @return the makers in the map an earlier run wrote in the same folder; none if there is no map
     * @throws IOException if the map can't be read
     */
    public static MakersFirst beside(final File neighbour) throws IOException {
        final File folder = neighbour == null ? null : neighbour.getAbsoluteFile().getParentFile();
        if (folder == null || !new File(folder, PrerequisiteMap.FILE).isFile()) {
            return none();
        }
        final File file = new File(folder, PrerequisiteMap.FILE);
        final String json = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        return of(Values.object(JsonText.parse(json), file.getName()));
    }

    /**
     * @param map the prerequisite map, as it is written
     * @return its makers
     */
    public static MakersFirst of(final Map<?, ?> map) {
        final MakersFirst first = new MakersFirst();
        Values.map(map, "endpoints").forEach((endpoint, chain) -> ((List<?>) chain).forEach(need -> {
            first.walk(String.valueOf(endpoint), (Map<?, ?>) need, 1);
            first.addOwnNeeds(String.valueOf(endpoint), (Map<?, ?>) need);
        }));
        return first;
    }

    // The makers of the rows an endpoint's own chain needs first, kept as its needs should it be a maker too
    private void addOwnNeeds(final String endpoint, final Map<?, ?> need) {
        Values.texts(need, "made_by").stream().filter(maker -> !maker.equals(endpoint))
                .forEach(maker -> ownNeeds.computeIfAbsent(endpoint, ignoredKey -> new HashSet<>()).add(maker));
    }

    private void walk(final String endpoint, final Map<?, ?> need, final int down) {
        final List<?> below = Values.list(need, "needs");
        for (final String maker : Values.texts(need, "made_by")) {
            depth.merge(maker, down, Math::max);
            waiting.computeIfAbsent(maker, ignoredKey -> new HashSet<>()).add(endpoint);
            below.forEach(each -> Values.texts((Map<?, ?>) each, "made_by").stream()
                    .filter(inner -> !inner.equals(maker))
                    .forEach(inner -> needs.computeIfAbsent(maker, ignoredKey -> new HashSet<>()).add(inner)));
        }
        below.forEach(each -> walk(endpoint, (Map<?, ?>) each, down + 1));
    }

    /**
     * @param endpoint an endpoint, by its method and path with braces
     * @return how far ahead it goes as a maker, higher first; 0 if it makes no row another endpoint waited on
     */
    public int rank(final String endpoint) {
        final int waitingOn = waiting.getOrDefault(endpoint, Collections.emptySet()).size();
        return depth.getOrDefault(endpoint, 0) * (MOST_WAITING + 1) + Math.min(MOST_WAITING, waitingOn);
    }

    /**
     * @param endpoint an endpoint, by its method and path with braces
     * @param making whether a maker, by its endpoint, is still being sent first
     * @return whether the endpoint is a maker to send now: still being made, and none it needs still being made
     */
    public boolean goesFirst(final String endpoint, final Predicate<String> making) {
        return rank(endpoint) > 0 && making.test(endpoint)
                && needsOf(endpoint).stream().noneMatch(making);
    }

    /**
     * @param routes the routes to send alone, each a method and the end of a path as an API document lists it, such
     *     as {@code GET /v1/loans/{loanId}}; none for every route
     * @return these makers, sending only those routes and the makers they need
     */
    public MakersFirst targeting(final List<String> routes) {
        targets = new ArrayList<>(routes);
        sent = null;
        return this;
    }

    /**
     * @param endpoint an endpoint, by its method and path with braces
     * @return whether it is sent: every endpoint with no targets, else a target, a maker of rows a target waits on,
     *     and the makers those makers need
     */
    public boolean sends(final String endpoint) {
        if (targets.isEmpty()) {
            return true;
        }
        if (sent == null) {
            sent = new HashSet<>();
            waiting.forEach((maker, waiters) -> addWithNeeds(waiters.stream().anyMatch(this::isTarget) ? maker : ""));
        }
        return isTarget(endpoint) || sent.contains(endpoint);
    }

    private void addWithNeeds(final String maker) {
        if (!maker.isEmpty() && sent.add(maker)) {
            needsOf(maker).forEach(this::addWithNeeds);
        }
    }

    private boolean isTarget(final String endpoint) {
        return targets.stream().map(target -> target.split(" ", 2)).anyMatch(target -> target.length == 2
                && endpoint.startsWith(target[0] + " ") && endpoint.endsWith(target[1]));
    }

    private Set<String> needsOf(final String maker) {
        return ownNeeds.containsKey(maker) ? ownNeeds.get(maker) : needs.getOrDefault(maker, Collections.emptySet());
    }
}
