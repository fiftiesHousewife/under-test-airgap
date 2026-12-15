package io.github.fiftieshousewife.airgap.testbench.fortesting;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The rows the test bench made up for the explorer, as the tests' seed rows: a changeset for each table, in the context
// airgap-seed, so a table found later gets a changeset of its own and one written is never changed. Each test meets
// the rows the explorer met; a team that seeds its own way leaves the context out.
final class SeedRows {

    static final String CONTEXT = "airgap-seed";
    private static final Pattern INSERT = Pattern.compile("(?m)^INSERT INTO (\\S+) .*$");

    private SeedRows() {
    }

    // madeUp: the loop's made-up rows changeset. Each table's seed changeset by its id, in the order the loop wrote
    // the rows
    static Map<String, String> of(final String madeUp) {
        final Map<String, StringBuilder> rows = new LinkedHashMap<>();
        final Matcher insert = INSERT.matcher(madeUp);
        while (insert.find()) {
            rows.computeIfAbsent(insert.group(1), ignored -> new StringBuilder()).append(insert.group()).append('\n');
        }
        final Map<String, String> seeds = new LinkedHashMap<>();
        rows.forEach((table, inserts) -> seeds.put("airgap:seed-" + table, "\n-- changeset airgap:seed-" + table
                + " context:" + CONTEXT + "\n-- airgap: the rows the explorer met\n" + inserts
                + "-- rollback DELETE FROM " + table + ";\n"));
        return seeds;
    }
}
