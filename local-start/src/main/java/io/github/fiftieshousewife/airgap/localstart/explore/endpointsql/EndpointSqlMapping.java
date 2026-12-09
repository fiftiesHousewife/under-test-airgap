package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * The mapping of each endpoint of an application, an API operation or a page's form or link, to the SQL its requests
 * made the application send: each parameter mapped to the columns its value reached, by the rule that matched it; where
 * each other bound value came from; the tables written; and each query that found no row. It reads the SQL record the
 * agent writes in a local start, holding bound values and results, the lines each request caused given to it as the
 * explorer sends; and is written as {@value #FILE} in the loop's folder
 * (schema/airgap-endpoint-sql-mapping.schema.json).
 */
public final class EndpointSqlMapping {

    public static final String FILE = "endpoint-sql-mapping.json";

    private final RecordReader reader = new RecordReader();
    private final PlaceholderColumns placeholders = new PlaceholderColumns();
    private final ValueOrigins valueFlow = new ValueOrigins();
    private final RowValues rowValues = new RowValues();
    private final Map<String, Endpoint> endpoints = new TreeMap<>();

    /**
     * @param lines what the record held before the explorer started, for each statement's SQL and the values read
     * @return a mapping that has seen them, with no endpoint yet
     */
    public static EndpointSqlMapping after(final String lines) {
        final EndpointSqlMapping map = new EndpointSqlMapping();
        map.reader.read(lines).stream().filter(Got.class::isInstance)
                .forEach(got -> {
                    map.valueFlow.noted((Got) got, "", null);
                    map.rowValues.noted((Got) got, "");
                });
        return map;
    }

    /**
     * @param record the SQL record, or a file that isn't there yet
     * @return a mapping that has seen what it holds now
     * @throws IOException if it can't be read
     */
    public static EndpointSqlMapping after(final File record) throws IOException {
        return after(record.isFile() ? new String(Files.readAllBytes(record.toPath()), StandardCharsets.UTF_8) : "");
    }

    /**
     * @param endpoint the endpoint, as the explorer names it
     * @param fields the value each parameter was sent with
     * @param lines the lines the SQL record gained while the request was answered
     */
    public void sent(final String endpoint, final Map<String, String> fields, final String lines) {
        new RequestReading(fields, named(endpoint), this).read(reader.read(lines));
    }

    /**
     * @param endpoint the endpoint a request was last sent to, as sent() named it
     * @param status the status it responded with
     */
    public void responded(final String endpoint, final int status) {
        named(endpoint).responded(status);
    }

    /**
     * @param endpoint the endpoint, as sent() named it
     * @param field one of its parameters
     * @return the values rows hold in the columns the parameter's value was looked up by, newest first; none while
     *     its unique value marker has reached no lookup
     */
    public Optional<List<String>> inRows(final String endpoint, final String field) {
        final Endpoint way = endpoints.get(nameOf(endpoint));
        final List<String> columns = way == null ? Collections.emptyList() : way.lookedUpBy(field);
        return columns.isEmpty() ? Optional.empty() : Optional.of(columns.stream()
                .flatMap(column -> rowValues.of(column).stream()).distinct().collect(Collectors.toList()));
    }

    private Endpoint named(final String endpoint) {
        return endpoints.computeIfAbsent(nameOf(endpoint), name -> new Endpoint());
    }

    // An endpoint by its name as the explorer's log names it, its path's parameters in braces
    private static String nameOf(final String endpoint) {
        return endpoint.replace("%7B", "{").replace("%7D", "}");
    }

    /** @return the mapping, as JSON */
    public String json() {
        final Map<String, Object> json = new LinkedHashMap<>();
        endpoints.forEach((name, way) -> json.put(name, way.json()));
        return JsonWriting.of(json);
    }

    PlaceholderColumns columns() {
        return placeholders;
    }

    RowValues rows() {
        return rowValues;
    }

    ValueOrigins origins() {
        return valueFlow;
    }
}
