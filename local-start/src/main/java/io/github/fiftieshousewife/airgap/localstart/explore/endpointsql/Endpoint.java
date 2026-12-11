package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import io.github.fiftieshousewife.airgap.localstart.explore.keys.ColumnFacts;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;

// What the requests of one endpoint, an API operation or a page's form or link, made the application do in SQL: each
// parameter mapped to the columns its unique value marker reached; the columns a value reached that more than one
// parameter explains; where each other bound value came from; the tables written; and each query that found no row
final class Endpoint {

    private final Set<ParameterColumn> links = new LinkedHashSet<>();
    private final Map<String, Set<String>> ambiguous = new TreeMap<>();
    private final Map<String, Set<String>> traced = new TreeMap<>();
    private final Set<String> writes = new TreeSet<>();
    private final Set<String> writing = new TreeSet<>();
    private final Set<EmptyLookup> empty = new LinkedHashSet<>();
    private final Map<String, Integer> statuses = new TreeMap<>();
    private int requests;

    void counted() {
        requests++;
    }

    // The response's status; the tables the request changed count as its writes only with a 2xx
    void responded(final int status) {
        statuses.merge(Integer.toString(status), 1, Integer::sum);
        if (status / 100 == 2) {
            writes.addAll(writing);
        }
        writing.clear();
    }

    void linked(final ParameterColumn link) {
        links.add(link);
    }

    // The columns the parameter's value was looked up by
    List<String> lookedUpBy(final String field) {
        return links.stream().filter(link -> link.getField().equals(field) && link.getColumn().isLookup())
                .map(link -> link.getColumn().getName()).distinct().collect(Collectors.toList());
    }

    // The fewest characters any column the parameter's value reached holds; none if it reached no text column
    OptionalInt mostCharacters(final String field, final ColumnFacts schema) {
        return links.stream().filter(link -> link.getField().equals(field))
                .map(link -> schema.mostCharacters(link.getColumn().getName())).filter(OptionalInt::isPresent)
                .mapToInt(OptionalInt::getAsInt).min();
    }

    // An endpoint by its name as the explorer's log names it, its path's parameters in braces
    static String nameOf(final String endpoint) {
        return endpoint.replace("%7B", "{").replace("%7D", "}");
    }

    void explainedByMany(final Column column, final Collection<String> fields) {
        ambiguous.computeIfAbsent(column.getName(), ignoredName -> new TreeSet<>()).addAll(fields);
    }

    void tracedTo(final Column column, final Origin origin) {
        traced.computeIfAbsent(column.getName(), ignoredName -> new TreeSet<>()).add(origin.described());
    }

    void wrote(final String table) {
        writing.add(table);
    }

    void foundNoRow(final EmptyLookup lookup) {
        empty.add(lookup);
    }

    // The tables in which a query a parameter's value reached found no row, and in which no row has been seen
    Set<String> lacking(final Predicate<String> holdsRows) {
        return empty.stream().filter(lookup -> !lookup.getFields().isEmpty()).map(EmptyLookup::getTable)
                .filter(table -> !table.isEmpty() && !holdsRows.test(table))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    Set<String> foundEmpty() {
        return empty.stream().map(EmptyLookup::getTable).filter(table -> !table.isEmpty())
                .collect(Collectors.toCollection(TreeSet::new));
    }

    Map<String, Object> json() {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("requests", requests);
        json.put("responses", new LinkedHashMap<>(statuses));
        json.put("parameters", parameters());
        json.put("ambiguous", listed(ambiguous));
        json.put("other_values", listed(traced));
        json.put("writes", new ArrayList<>(writes));
        final List<Map<String, Object>> lookups = new ArrayList<>();
        empty.forEach(each -> lookups.add(lookup(each)));
        json.put("found_no_row", lookups);
        return json;
    }

    private Map<String, List<Map<String, String>>> parameters() {
        final Map<String, List<Map<String, String>>> fields = new TreeMap<>();
        links.forEach(each -> fields.computeIfAbsent(each.getField(), ignored -> new ArrayList<>()).add(link(each)));
        return fields;
    }

    private static Map<String, String> link(final ParameterColumn each) {
        final Map<String, String> link = new LinkedHashMap<>();
        link.put("column", each.getColumn().getName());
        link.put("how", each.getColumn().getHow());
        link.put("statement", each.getColumn().getKind());
        link.put("rule", each.getRule());
        return link;
    }

    private static Map<String, List<String>> listed(final Map<String, Set<String>> sets) {
        final Map<String, List<String>> lists = new TreeMap<>();
        sets.forEach((name, set) -> lists.put(name, new ArrayList<>(set)));
        return lists;
    }

    private static Map<String, Object> lookup(final EmptyLookup lookup) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("table", lookup.getTable());
        json.put("columns", lookup.getColumns());
        json.put("parameters", lookup.getFields());
        return json;
    }
}
