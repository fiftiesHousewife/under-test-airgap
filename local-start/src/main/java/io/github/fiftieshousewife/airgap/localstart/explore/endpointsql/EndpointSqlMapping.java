package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import io.github.fiftieshousewife.airgap.localstart.explore.keys.ReferencedColumns;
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
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * The mapping of each endpoint, an API operation or a page's form or link, to the SQL its requests made the application
 * send: each parameter mapped to the columns its value reached, by the rule that matched it; where each other bound
 * value came from; the tables written; and each query that found no row. It reads the SQL record of a local start, the
 * lines each request caused given to it as the explorer sends, and is written as {@value #FILE} in the loop's folder.
 */
public final class EndpointSqlMapping implements SqlFacts {

    public static final String FILE = "endpoint-sql-mapping.json";

    private final RecordReader reader = new RecordReader();
    private final PlaceholderColumns placeholders = new PlaceholderColumns();
    private final ValueOrigins valueFlow = new ValueOrigins();
    private final RowValues rowValues = new RowValues();
    private final Map<String, Endpoint> endpoints = new TreeMap<>();
    private ReferencedColumns referred = ReferencedColumns.read("");
    private RequestReading last;

    /**
     * @param lines what the record held before the explorer started, for each statement's SQL and the values read
     * @return a mapping that has seen them, with no endpoint yet
     */
    public static EndpointSqlMapping after(final String lines) {
        final EndpointSqlMapping map = new EndpointSqlMapping();
        map.reader.read(lines).stream().filter(Got.class::isInstance).map(Got.class::cast).forEach(got -> {
            map.valueFlow.noted(got, "", null);
            map.rowValues.noted(got, "");
        });
        return map;
    }

    /**
     * @param record the SQL record, or a file that isn't there yet
     * @return a mapping that has seen what it holds now, and knows the foreign keys logged beside it
     * @throws IOException if it can't be read
     */
    public static EndpointSqlMapping after(final File record) throws IOException {
        final EndpointSqlMapping map = after(record.isFile()
                ? new String(Files.readAllBytes(record.toPath()), StandardCharsets.UTF_8) : "");
        map.referred = ReferencedColumns.beside(record);
        return map;
    }

    /**
     * @param endpoint the endpoint, as the explorer names it
     * @param fields the value each parameter was sent with
     * @param lines the lines the SQL record gained while the request was answered
     */
    public void sent(final String endpoint, final Map<String, String> fields, final String lines) {
        last = new RequestReading(fields, named(endpoint), this);
        last.read(reader.read(lines));
    }

    @Override
    public Set<String> lastNotFound() {
        return last == null ? Collections.emptySet() : Collections.unmodifiableSet(last.fieldsNotFound());
    }

    @Override
    public Set<String> lastKeysRefused() {
        return last == null ? Collections.emptySet() : Collections.unmodifiableSet(last.fieldsRefused());
    }

    @Override
    public Set<String> lastGenerated() {
        return last == null ? Collections.emptySet() : Collections.unmodifiableSet(last.keysGenerated());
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
    @Override
    public Optional<List<String>> apply(final String endpoint, final String field) {
        final Endpoint way = endpoints.get(nameOf(endpoint));
        final List<String> columns = way == null ? Collections.emptyList() : way.lookedUpBy(field);
        return columns.isEmpty() ? Optional.empty() : Optional.of(columns.stream()
                .flatMap(column -> rowValues.of(column).stream()).distinct().collect(Collectors.toList()));
    }

    /**
     * @param endpoint the endpoint, as sent() named it
     * @return the tables in which its requests' queries found no row
     */
    public Set<String> foundEmpty(final String endpoint) {
        final Endpoint way = endpoints.get(nameOf(endpoint));
        return way == null ? Collections.emptySet() : way.foundEmpty();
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

    ReferencedColumns keys() {
        return referred;
    }

    RowValues rows() {
        return rowValues;
    }

    ValueOrigins origins() {
        return valueFlow;
    }
}
