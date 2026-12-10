package io.github.fiftieshousewife.airgap.localstart.explore.prerequisites;

import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * The prerequisite map: for each endpoint the explorer got no 2xx from, the rows it needs first, in the order they have
 * to be made, read from the endpoint-to-SQL mapping with no request sent. A chain starts at each lookup a value the
 * explorer sent reached and found no row for; names the table's maker, the create whose 2xx inserted rows into it, else
 * the create paired with a route that looked it up, else SQL; and follows the maker's own lookups that found no row,
 * until a table holds rows or repeats. The application's lookups decide the chains, since an old schema often marks a
 * foreign key nullable that the application still needs. Written as {@value #FILE} in the loop's folder.
 */
public final class PrerequisiteMap {

    public static final String FILE = "prerequisite-map.json";

    private final Map<String, List<Need>> needs = new TreeMap<>();
    private final Set<String> noSuccess = new HashSet<>();

    private PrerequisiteMap() {
    }

    /**
     * @param mapping the endpoint-to-SQL mapping, as it is written, by each endpoint's method and path
     * @param heldAtStart the tables that held rows as the explorer started
     * @return the map
     */
    public static PrerequisiteMap of(final Map<?, ?> mapping, final Set<String> heldAtStart) {
        final Map<String, MappedEndpoint> endpoints = new LinkedHashMap<>();
        mapping.forEach((key, json) -> endpoints.put(String.valueOf(key), new MappedEndpoint(String.valueOf(key),
                (Map<?, ?>) json)));
        final Chains chains = new Chains(endpoints, new Makers(endpoints.values(), endpoints.keySet()), heldAtStart);
        final PrerequisiteMap map = new PrerequisiteMap();
        endpoints.values().stream().filter(endpoint -> !endpoint.succeeded()).forEach(endpoint -> {
            final List<Need> found = chains.of(endpoint, new HashSet<>());
            if (!found.isEmpty()) {
                map.needs.put(endpoint.key(), found);
                map.noSuccess.add(endpoint.key());
            }
        });
        return map;
    }

    /**
     * Keeps the needs an earlier run's map found too, since every run starts from the same data: a run that made a
     * row first by chance finds no need for it, and the next run would send its endpoint before its maker.
     *
     * @param earlier the earlier run's map, as it is written; empty if there is none
     * @return this map, holding each endpoint's needs from both, this run's first
     */
    public PrerequisiteMap with(final Map<?, ?> earlier) {
        Values.map(earlier, "endpoints").forEach((endpoint, chain) -> {
            final List<Need> kept = needs.computeIfAbsent(String.valueOf(endpoint), key -> new ArrayList<>());
            ((List<?>) chain).stream().map(each -> Need.from((Map<?, ?>) each))
                    .filter(need -> kept.stream().noneMatch(each -> each.getTable().equals(need.getTable())))
                    .forEach(kept::add);
        });
        return this;
    }

    /**
     * @return each first row to make, at the end of a chain, with how many endpoints this run got no 2xx from wait on
     *     it and its maker, the most waited on first, as
     *     {@code 96 endpoints wait on m_product_loan: POST /loanproducts (paired)}
     */
    public List<String> firstRows() {
        final Map<String, Set<String>> waiting = new TreeMap<>();
        final Map<String, Maker> makers = new TreeMap<>();
        needs.forEach((endpoint, each) -> each.stream().filter(need -> noSuccess.contains(endpoint))
                .flatMap(need -> need.outermost().stream()).forEach(end -> {
                    waiting.computeIfAbsent(end.getTable(), table -> new TreeSet<>()).add(endpoint);
                    makers.put(end.getTable(), end.getMaker());
                }));
        return waiting.entrySet().stream()
                .sorted(Comparator.comparing((Map.Entry<String, Set<String>> entry) -> -entry.getValue().size())
                        .thenComparing(Map.Entry::getKey))
                .map(entry -> described(entry.getKey(), entry.getValue().size(), makers.get(entry.getKey())))
                .collect(Collectors.toList());
    }

    /**
     * @param endpoint an endpoint, by its method and path with braces
     * @return its chains as lines, each a table it needs, the fields that reached it and its maker, a row the maker
     *     needs indented below; none if it needs no row
     */
    public List<String> chainOf(final String endpoint) {
        final List<String> lines = new ArrayList<>();
        needs.getOrDefault(endpoint, new ArrayList<>()).forEach(need -> lines.addAll(need.lines("")));
        return lines;
    }

    /** @return the map as JSON: each endpoint's needs, and the first rows to make */
    public String json() {
        final Map<String, Object> json = new LinkedHashMap<>();
        final Map<String, Object> endpoints = new LinkedHashMap<>();
        needs.forEach((endpoint, each) -> endpoints.put(endpoint, each.stream().map(Need::json)
                .collect(Collectors.toList())));
        json.put("first_rows", new ArrayList<>(firstRows()));
        json.put("endpoints", endpoints);
        return JsonWriting.of(json);
    }

    private static String described(final String table, final int waiting, final Maker maker) {
        return waiting + (waiting == 1 ? " endpoint waits" : " endpoints wait") + " on " + table + ": "
                + maker.described();
    }
}
