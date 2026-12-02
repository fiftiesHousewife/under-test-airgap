package io.github.fiftieshousewife.airgap.localstart.schemas;

import java.util.ArrayList;
import java.util.List;

/** One statement's shape as the agent recorded it, with its placeholders' kinds and the code that sent it. */
public final class RecordedStatement {

    private final String sql;
    private final List<String> placeholders;
    private final String caller;

    RecordedStatement(final String sql, final List<String> placeholders, final String caller) {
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
     * @param placeholder a placeholder, from 0, in the order the shape has them
     * @return its kind: param for one the application wrote, string, number or typed:type for a literal
     */
    String kindOf(final int placeholder) {
        return placeholder < placeholders.size() ? placeholders.get(placeholder) : "param";
    }

    /**
     * @param placeholder a placeholder the application wrote, from 0, in the order the shape has them
     * @return its position as JDBC counts the placeholders a value is bound to, from 1
     */
    int positionOf(final int placeholder) {
        int position = 0;
        for (int each = 0; each <= placeholder && each < placeholders.size(); each++) {
            position += "param".equals(placeholders.get(each)) ? 1 : 0;
        }
        return placeholders.isEmpty() ? placeholder + 1 : position;
    }
}
