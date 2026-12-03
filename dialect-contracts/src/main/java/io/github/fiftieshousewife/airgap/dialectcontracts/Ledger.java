package io.github.fiftieshousewife.airgap.dialectcontracts;

import io.github.fiftieshousewife.airgap.dialects.Outcomes;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * What happened to a replayed corpus: each change and how it ran, and under it each statement the rules changed or
 * skipped, with what did it and the statement's start. A statement told outside any change the corpus lists, such as
 * the migration tool's own, is listed at the end under the change it came in.
 */
public final class Ledger implements Outcomes {

    private static final int HEAD_LENGTH = 100;
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private final Map<String, List<String>> outcomes = new LinkedHashMap<>();
    private String change = "(before any change)";

    /** @param starting the change whose statements come next */
    public synchronized void starts(final String starting) {
        this.change = starting;
    }

    @Override
    public synchronized void record(final String sql, final String outcome) {
        outcomes.computeIfAbsent(change, key -> new ArrayList<>()).add("    " + outcome + " | " + head(sql));
    }

    /**
     * @param changes each change and how it ran, as {@code <change> <how>}, in the order run
     * @return the ledger, a line each
     */
    public synchronized List<String> lines(final List<String> changes) {
        final Map<String, List<String>> left = new LinkedHashMap<>(outcomes);
        final List<String> lines = new ArrayList<>();
        for (final String each : changes) {
            lines.add(each);
            final List<String> told = left.remove(each.substring(0, each.lastIndexOf(' ')));
            if (told != null) {
                lines.addAll(told);
            }
        }
        left.forEach((key, told) -> {
            lines.add(key + " (not a change the corpus lists)");
            lines.addAll(told);
        });
        return lines;
    }

    // The statement's start, on one line
    private static String head(final String sql) {
        final String flat = SPACES.matcher(sql.trim()).replaceAll(" ");
        return flat.length() <= HEAD_LENGTH ? flat : flat.substring(0, HEAD_LENGTH) + "...";
    }
}
