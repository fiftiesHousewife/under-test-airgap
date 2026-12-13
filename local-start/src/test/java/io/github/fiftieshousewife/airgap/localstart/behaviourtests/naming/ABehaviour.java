package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// A behaviour as the explorer keeps it, built field by field for a test: put("/labels/{id}").status(200)
// .sent("name", "Bills").ran("update label set name = ? where id = ?")
final class ABehaviour {

    private final Map<String, Object> fields = new LinkedHashMap<>();
    private final List<Map<String, Object>> rowsWritten = new ArrayList<>();
    private final Map<String, String> values = new LinkedHashMap<>();

    private ABehaviour(final String method, final String address) {
        fields.put("method", method);
        fields.put("address", address);
    }

    static ABehaviour get(final String address) {
        return new ABehaviour("GET", address);
    }

    static ABehaviour post(final String address) {
        return new ABehaviour("POST", address);
    }

    static ABehaviour put(final String address) {
        return new ABehaviour("PUT", address);
    }

    static ABehaviour delete(final String address) {
        return new ABehaviour("DELETE", address);
    }

    ABehaviour status(final int status) {
        fields.put("status", status);
        return this;
    }

    ABehaviour operation(final String operation) {
        fields.put("operation", operation);
        return this;
    }

    ABehaviour sent(final String name, final String value) {
        values.put(name, value);
        fields.put("values", values);
        return this;
    }

    // Each statement the request ran, kept as the explorer keeps it
    ABehaviour ran(final String... statements) {
        fields.put("statements", new ArrayList<>(Arrays.asList(statements)));
        return this;
    }

    // A row its test checks, as the explorer keeps it: the table, as database/table, and inserted, updated or deleted
    ABehaviour wrote(final String table, final String change) {
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put("table", table);
        row.put("change", change);
        rowsWritten.add(row);
        fields.put("rows_written", rowsWritten);
        return this;
    }

    Map<?, ?> asMap() {
        return fields;
    }

    // The values a class's first success sent, by name then value in turn
    static Map<String, String> firstSent(final String... namesAndValues) {
        final Map<String, String> first = new LinkedHashMap<>();
        for (int at = 0; at < namesAndValues.length; at += 2) {
            first.put(namesAndValues[at], namesAndValues[at + 1]);
        }
        return first;
    }
}
