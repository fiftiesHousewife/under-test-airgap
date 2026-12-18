package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import io.github.fiftieshousewife.airgap.testbench.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.agentapi.ReportFiles;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The comparisons the agent kept for each request the explorer sent, from {@code <report>-comparisons.jsonl}, read as
 * it grows and kept by the request's id. Empty when the agent kept none, as it doesn't for an application whose
 * packages the settings don't list.
 */
public final class ComparisonRecords {

    static final String FILE = ReportFiles.REPORT.replace(".jsonl", "-comparisons.jsonl");

    private final GrowingFile comparisons;
    private final Map<String, List<Comparison>> kept = new HashMap<>();

    /**
     * @param folder where the agent's report is
     * @throws IOException if the record can't be read
     */
    public ComparisonRecords(final File folder) throws IOException {
        this.comparisons = new GrowingFile(new File(folder, FILE));
        comparisons.gained();
    }

    /**
     * @param id the id a request was sent with
     * @return the comparisons its code made, in order
     * @throws IOException if the record can't be read
     */
    public List<Comparison> of(final String id) throws IOException {
        for (final String line : comparisons.gained().split("\n")) {
            if (!line.isEmpty()) {
                final Map<?, ?> compared = (Map<?, ?>) JsonText.parse(line);
                kept.computeIfAbsent(String.valueOf(compared.get("id")), ignored -> new ArrayList<>())
                        .add(read(compared));
            }
        }
        return kept.getOrDefault(id, Collections.emptyList());
    }

    private static Comparison read(final Map<?, ?> compared) {
        return new Comparison(String.valueOf(compared.get("kind")), text(compared.get("read")),
                texts(compared.get("values")), texts(compared.get("among")),
                new Outcome(text(compared.get("at")), text(compared.get("relation")), text(compared.get("outcome")))
                        .withPlace(placeOf(compared)));
    }

    // The comparison's line and which comparison of its method it is; the line alone where the record holds no more
    private static String placeOf(final Map<?, ?> compared) {
        final String at = text(compared.get("at"));
        final Object comparison = compared.get("comparison");
        return at == null || !(comparison instanceof Number) ? at
                : String.format(Locale.ROOT, "%s#%d", at, ((Number) comparison).intValue());
    }

    private static String text(final Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static List<String> texts(final Object listed) {
        return listed instanceof List
                ? ((List<?>) listed).stream().map(ComparisonRecords::text).collect(Collectors.toList())
                : Collections.emptyList();
    }
}
