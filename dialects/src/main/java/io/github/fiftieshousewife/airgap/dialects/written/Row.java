package io.github.fiftieshousewife.airgap.dialects.written;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** A row a request inserted, updated or deleted, with its columns by their lowercased names. */
public final class Row {

    /** How a request changed a row. */
    public enum Change { INSERTED, UPDATED, DELETED }

    private final Change change;
    private final Map<String, String> values = new LinkedHashMap<>();

    private Row(final Change change) {
        this.change = change;
    }

    public static Row inserted() {
        return new Row(Change.INSERTED);
    }

    public static Row updated() {
        return new Row(Change.UPDATED);
    }

    public static Row deleted() {
        return new Row(Change.DELETED);
    }

    /** @param change inserted, updated or deleted, in any case, as a generated test passes it by reflection */
    public static Row of(final String change) {
        return new Row(Change.valueOf(change.toUpperCase(Locale.ROOT)));
    }

    public Row with(final String column, final String value) {
        values.put(column.toLowerCase(Locale.ROOT), value);
        return this;
    }

    public boolean isUpdate() {
        return change == Change.UPDATED;
    }

    public Map<String, String> columns() {
        return Collections.unmodifiableMap(values);
    }

    /** @return whether this row was changed as the expected one was, and holds each value it names */
    public boolean holds(final Row expected) {
        return change == expected.change && expected.values.entrySet().stream().allMatch(column ->
                values.containsKey(column.getKey()) && Objects.equals(values.get(column.getKey()), column.getValue()));
    }

    @Override
    public boolean equals(final Object other) {
        return other instanceof Row && change == ((Row) other).change && values.equals(((Row) other).values);
    }

    @Override
    public int hashCode() {
        return Objects.hash(change, values);
    }

    // inserted with name = new, percentage = 5.25
    @Override
    public String toString() {
        final StringBuilder text = new StringBuilder(change.name().toLowerCase(Locale.ROOT)).append(" with ");
        values.forEach((column, value) -> text.append(column).append(" = ").append(value).append(", "));
        return text.substring(0, text.length() - 2);
    }
}
