package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * An INSERT's values: the columns it lists, if it lists them; otherwise how many values it gives by position, which
 * of them are NULL, and which placeholder gives each.
 */
public final class Values {

    private final List<String> columns = new ArrayList<>();
    private final List<Integer> nulls = new ArrayList<>();
    private final Map<Integer, Integer> placeholders = new HashMap<>();
    private int count;

    /** @return the columns an INSERT lists, in order, or none */
    public List<String> getColumns() {
        return Collections.unmodifiableList(columns);
    }

    /** @return how many values an INSERT gives by position, with no columns listed, or 0 */
    public int getPositional() {
        return columns.isEmpty() ? count : 0;
    }

    /** @return the positions, from 0, of the values written as NULL */
    public List<Integer> getNulls() {
        return Collections.unmodifiableList(nulls);
    }

    /** @param position a value's position, from 0 @return the placeholder that gives it, from 0, or null */
    public Integer placeholderAt(final int position) {
        return placeholders.get(position);
    }

    int count() {
        return count;
    }

    void addColumn(final String column) {
        columns.add(column);
    }

    void addValue(final boolean isNull, final Integer placeholder) {
        if (isNull) {
            nulls.add(count);
        }
        if (placeholder != null) {
            placeholders.put(count, placeholder);
        }
        count++;
    }
}
