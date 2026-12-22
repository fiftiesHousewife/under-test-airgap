package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import java.util.List;
import java.util.Locale;
import lombok.Value;

/**
 * A query a request ran, as the agent recorded it: the code that ran it, as {@code class.method(File.java:line)}; its
 * SQL, each value a placeholder; and the value bound to each placeholder in order, as text, null for SQL's null.
 */
@Value
public class RecordedQuery {
    String caller;
    String sql;
    List<String> values;

    /** @return whether it only reads: a select, or a select after a with clause */
    public boolean isQuery() {
        final String start = sql.trim().toLowerCase(Locale.ROOT);
        return start.startsWith("select") || start.startsWith("with");
    }
}
