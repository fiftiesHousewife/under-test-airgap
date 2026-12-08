package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

// What the requests of one endpoint, an API operation or a page's form or link, made the application do in SQL: each
// field linked to the columns its value reached; the columns a value reached that more than one parameter explains;
// where each other bound value came from; the tables written; and each query that found no row
final class Endpoint {

    private final Set<ParameterColumn> links = new LinkedHashSet<>();
    private final Map<String, Set<String>> ambiguous = new TreeMap<>();
    private final Map<String, Set<String>> traced = new TreeMap<>();
    private final Set<String> writes = new TreeSet<>();
    private final Set<EmptyLookup> empty = new LinkedHashSet<>();
    private int requests;

    void counted() {
        requests++;
    }

    void linked(final ParameterColumn link) {
        links.add(link);
    }

    void explainedByMany(final Column column, final Collection<String> fields) {
        ambiguous.computeIfAbsent(column.getName(), name -> new TreeSet<>()).addAll(fields);
    }

    void tracedTo(final Column column, final Origin origin) {
        traced.computeIfAbsent(column.getName(), name -> new TreeSet<>()).add(origin.described());
    }

    void wrote(final String table) {
        writes.add(table);
    }

    void foundNoRow(final EmptyLookup lookup) {
        empty.add(lookup);
    }

    Map<String, Object> json() {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("requests", requests);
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
        for (final ParameterColumn each : links) {
            final Map<String, String> link = new LinkedHashMap<>();
            link.put("column", each.getColumn().getName());
            link.put("how", each.getColumn().getHow());
            link.put("statement", each.getColumn().getKind());
            link.put("rule", each.getRule());
            fields.computeIfAbsent(each.getField(), field -> new ArrayList<>()).add(link);
        }
        return fields;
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
