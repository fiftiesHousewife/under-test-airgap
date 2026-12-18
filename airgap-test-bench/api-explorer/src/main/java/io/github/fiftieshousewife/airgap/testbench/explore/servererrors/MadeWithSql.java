package io.github.fiftieshousewife.airgap.testbench.explore.servererrors;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The rows the explorer made or set with SQL in a run: each row it made, by its table and key, and each table it set
 * rows in with an update, whose rows' keys it doesn't hold. A request that read one of those tables and sent the key
 * of a row made there met that row; one that read a table rows were set in may have met one.
 */
public final class MadeWithSql {

    private final Map<String, Set<String>> keys = new HashMap<>();
    private final Set<String> setIn = new HashSet<>();

    /**
     * @param table the table, by its plain name
     * @param key the key of the row made, or null for rows set with an update
     */
    public void note(final String table, final String key) {
        if (key == null) {
            setIn.add(table);
        } else {
            keys.computeIfAbsent(table, ignored -> new HashSet<>()).add(key);
        }
    }

    /**
     * @param read the tables a request read, by their plain names
     * @param sent the values the request sent
     * @return the first table where the request met a row made or set with SQL
     */
    public Optional<String> firstMet(final Collection<String> read, final Collection<String> sent) {
        return read.stream().filter(table -> met(table, sent)).findFirst();
    }

    private boolean met(final String table, final Collection<String> sent) {
        return setIn.contains(table)
                || keys.getOrDefault(table, Collections.emptySet()).stream().anyMatch(sent::contains);
    }
}
