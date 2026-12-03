package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One statement's shape as the agent recorded it, with its placeholders' kinds and the code that sent it. */
public final class RecordedStatement {

    private static final Map<String, String> LITERALS = new HashMap<>();

    static {
        LITERALS.put("string", "'x'");
        LITERALS.put("number", "1");
        LITERALS.put("typed:date", "DATE '2000-01-01'");
        LITERALS.put("typed:timestamp", "TIMESTAMP '2000-01-01 00:00:00'");
        LITERALS.put("typed:time", "TIME '00:00:00'");
        LITERALS.put("typed:interval", "INTERVAL '1' DAY");
    }

    private final String sql;
    private final List<String> placeholders;
    private final String caller;

    /**
     * @param sql its shape
     * @param placeholders each placeholder's kind, in order
     * @param caller where in the application it was sent from
     */
    public RecordedStatement(final String sql, final List<String> placeholders, final String caller) {
        this.sql = sql;
        this.placeholders = new ArrayList<>(placeholders);
        this.caller = caller;
    }

    /** @return its shape */
    public String getSql() {
        return sql;
    }

    /** @return the code that sent it */
    public String getCaller() {
        return caller;
    }

    /**
     * @return its shape with a literal of its kind again for each literal's placeholder, so it compiles where a
     *     placeholder can't stand ({@code INTERVAL ?}): {@code 'x'}, {@code 1}, {@code DATE '2000-01-01'} and the
     *     like; the application's own placeholders kept
     */
    public String checkable() {
        final StringBuilder checkable = new StringBuilder();
        int placeholder = 0;
        for (final char each : sql.toCharArray()) {
            if (each == '?') {
                checkable.append(LITERALS.getOrDefault(kindOf(placeholder++), "?"));
            } else {
                checkable.append(each);
            }
        }
        return checkable.toString();
    }

    /**
     * @param placeholder a placeholder's place from 0 in the shape
     * @return its kind: param for one the application wrote, string, number or typed:&lt;type&gt; for a literal
     */
    public String kindOf(final int placeholder) {
        return placeholder < placeholders.size() ? placeholders.get(placeholder) : "param";
    }

    /**
     * @param placeholder a placeholder's place from 0 in the shape
     * @return its position as JDBC counts those a value is bound to, from 1
     */
    public int positionOf(final int placeholder) {
        int position = 0;
        for (int each = 0; each <= placeholder && each < placeholders.size(); each++) {
            position += "param".equals(placeholders.get(each)) ? 1 : 0;
        }
        return placeholders.isEmpty() ? placeholder + 1 : position;
    }
}
