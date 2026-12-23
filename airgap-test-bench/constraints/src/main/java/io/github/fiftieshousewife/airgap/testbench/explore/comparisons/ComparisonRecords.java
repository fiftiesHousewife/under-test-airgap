package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.ReportFiles;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.record.GrowingFile;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The comparisons the agent kept for each request the explorer sent: each request's outcomes, from
 * {@code <report>-comparisons/<id>.jsonl}, joined with the places and calls they name, from
 * {@code <report>-comparison-places.jsonl}, read as it grows. The agent completes a request's file as the request
 * ends, which may be just after its response arrives, so a request's file is waited for, a few seconds at most, once
 * the agent has made the folder. Empty when the agent kept none, as it doesn't for an application whose packages the
 * settings don't list.
 */
public final class ComparisonRecords {

    static final String PLACES = ReportFiles.REPORT.replace(".jsonl", "-comparison-places.jsonl");
    static final String FOLDER = ReportFiles.REPORT.replace(".jsonl", "-comparisons");

    private static final Pattern PLAIN = Pattern.compile("[A-Za-z0-9_-][A-Za-z0-9._-]{0,99}");
    private static final int WAITS = 50;
    private static final long WAIT_MILLIS = 100;
    private final File folder;
    private final GrowingFile table;
    private final PlacesTable places = new PlacesTable();

    /** @param folder where the agent's report is */
    public ComparisonRecords(final File folder) {
        this.folder = new File(folder, FOLDER);
        this.table = new GrowingFile(new File(folder, PLACES));
    }

    /**
     * @param id the id a request was sent with
     * @return the comparisons its code made, in order; none for an id that isn't a plain name
     * @throws IOException if the record can't be read
     */
    public List<Comparison> of(final String id) throws IOException {
        if (!PLAIN.matcher(id).matches() || !completed(file(id, ".jsonl"))) {
            return Collections.emptyList();
        }
        final File file = file(id, ".jsonl");
        places.add(table.gained());
        return Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)
                .stream()
                .filter(line -> !line.isEmpty())
                .map(line -> places.comparison((List<?>) JsonText.parse(line)))
                .collect(Collectors.toList());
    }

    /**
     * @param id the id a request was sent with
     * @param ending what follows the id in the file's name
     * @return the request's file in the folder the agent keeps each request's comparisons in
     * @throws IllegalArgumentException if the id isn't a plain name, of letters, digits, dots, dashes and underscores,
     *     as the agent keeps no file for one
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The id is checked as a plain name first")
    public File file(final String id, final String ending) {
        if (!PLAIN.matcher(id).matches()) {
            throw new IllegalArgumentException(String.format(Locale.ROOT, "%s isn't a plain request id", id));
        }
        return new File(folder, id + ending);
    }

    private boolean completed(final File file) throws IOException {
        for (int k = 0; k < WAITS && !file.isFile() && folder.isDirectory(); k++) {
            waited();
        }
        return file.isFile();
    }

    private static void waited() throws IOException {
        try {
            Thread.sleep(WAIT_MILLIS);
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
            throw new IOException("stopped waiting for a request's comparisons", stopped);
        }
    }
}
