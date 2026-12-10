package io.github.fiftieshousewife.airgap.localstart.explore.prerequisites;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// An endpoint-to-SQL mapping for the map's tests, an endpoint at a time, as the mapping writes it; each fact after
// failed() or succeeded() is the last endpoint's
final class MappingBuilder {

    private final Map<String, Object> endpoints = new LinkedHashMap<>();
    private Map<String, Object> last;

    MappingBuilder failed(final String endpoint, final int status) {
        return endpoint(endpoint, status);
    }

    MappingBuilder succeeded(final String endpoint) {
        return endpoint(endpoint, 200);
    }

    // The field's value was looked up in the table's id
    MappingBuilder looksUp(final String field, final String table) {
        final Map<String, Object> column = new LinkedHashMap<>();
        column.put("column", table + ".id");
        parameters().put(field, Arrays.asList(column));
        return this;
    }

    // A lookup of the table found no row; reached by these fields' values, or by none
    MappingBuilder foundNoRow(final String table, final String... fields) {
        final Map<String, Object> lookup = new LinkedHashMap<>();
        lookup.put("table", table);
        lookup.put("parameters", Arrays.asList(fields));
        list("found_no_row").add(lookup);
        return this;
    }

    MappingBuilder wrote(final String table) {
        list("writes").add(table);
        return this;
    }

    Map<String, Object> map() {
        return endpoints;
    }

    private MappingBuilder endpoint(final String endpoint, final int status) {
        last = new LinkedHashMap<>();
        final Map<String, Object> responses = new LinkedHashMap<>();
        responses.put(Integer.toString(status), 1);
        last.put("responses", responses);
        last.put("parameters", new LinkedHashMap<String, Object>());
        last.put("writes", new ArrayList<Object>());
        last.put("found_no_row", new ArrayList<Object>());
        endpoints.put(endpoint, last);
        return this;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parameters() {
        return (Map<String, Object>) last.get("parameters");
    }

    @SuppressWarnings("unchecked")
    private List<Object> list(final String name) {
        return (List<Object>) last.get(name);
    }
}
