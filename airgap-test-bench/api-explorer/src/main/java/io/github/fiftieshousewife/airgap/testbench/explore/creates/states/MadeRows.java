package io.github.fiftieshousewife.airgap.testbench.explore.creates.states;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntSupplier;

/**
 * The rows the creates made, kept for the commands on them through every depth of a run: the create that made each
 * table, by its route; a way to make another row through that create; the values a try sends in place of a row's
 * value once a fresh row stands in for one no command could move on; and the rows read for another reason than a
 * try's body (see BodyReads), as the creates run again after a login may send their value first.
 */
public final class MadeRows {

    private final Map<String, String> creates = new HashMap<>();
    private final Map<String, IntSupplier> again = new HashMap<>();
    private final Map<List<String>, String> standIns = new HashMap<>();
    private final BodyReads reads = new BodyReads();

    /**
     * @param table the table a create made a row in
     * @param route the route of the create that made it, as {@code POST /accounts}
     * @param another sends the create again to make another row, and gives the status
     */
    public void made(final String table, final String route, final IntSupplier another) {
        creates.putIfAbsent(table.toLowerCase(Locale.ROOT), route);
        again.putIfAbsent(route, another);
    }

    /** @return the route of the create that made a row in the table first, or empty */
    public String createOf(final String table) {
        return creates.getOrDefault(table.toLowerCase(Locale.ROOT), "");
    }

    /**
     * @param body a try's body
     * @return the body, each value a fresh row stands in for replaced by the fresh row's
     */
    public Map<String, String> pointed(final Map<String, String> body) {
        final Map<String, String> sent = new LinkedHashMap<>(body);
        sent.replaceAll(this::latest);
        return sent;
    }

    BodyReads bodyReads() {
        return reads;
    }

    // The status of the create sent again, 0 if it made no row before
    int another(final String route) {
        final IntSupplier made = again.get(route);
        return made == null ? 0 : made.getAsInt();
    }

    // The fresh row's value stands in for the old one's only in the field that sent it, as another field may send the
    // same value for a row of another table
    void point(final String field, final String from, final String to) {
        standIns.put(Arrays.asList(field, from), to);
    }

    private String latest(final String field, final String value) {
        String latest = value;
        while (latest != null && standIns.containsKey(Arrays.asList(field, latest))) {
            latest = standIns.get(Arrays.asList(field, latest));
        }
        return latest;
    }
}
