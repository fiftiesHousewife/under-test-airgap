package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import io.github.fiftieshousewife.airgap.agentapi.ReportFiles;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.record.GrowingFile;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * The methods of the application's own classes the agent kept for each request the explorer sent, from
 * {@code <report>-entered.jsonl}, each as {@code class.method(descriptor)}, read as the file grows and kept by the
 * request's id. Empty when the agent kept none, as it doesn't for an application whose packages the settings don't
 * list.
 */
public final class EnteredRecords {

    static final String FILE = ReportFiles.REPORT.replace(".jsonl", "-entered.jsonl");

    private final GrowingFile entered;
    private final Map<String, List<String>> byRequest = new HashMap<>();

    /**
     * @param folder where the agent's report is
     * @throws IOException if the record can't be read
     */
    public EnteredRecords(final File folder) throws IOException {
        this.entered = new GrowingFile(new File(folder, FILE));
        entered.gained();
    }

    /**
     * @param id the id a request was sent with
     * @return the methods serving it entered, in the order first entered
     * @throws IOException if the record can't be read
     */
    public List<String> of(final String id) throws IOException {
        for (final String line : entered.gained().split("\n")) {
            if (!line.isEmpty()) {
                final Map<?, ?> request = (Map<?, ?>) JsonText.parse(line);
                byRequest.put(String.valueOf(request.get("id")), ((List<?>) request.get("methods")).stream()
                        .map(String::valueOf).collect(Collectors.toList()));
            }
        }
        return byRequest.getOrDefault(id, Collections.emptyList());
    }

    /**
     * @param id the id of the request asked about, read each time
     * @return the methods that request entered, each time asked
     */
    public Supplier<List<String>> ofEach(final Supplier<String> id) {
        return () -> {
            try {
                return of(id.get());
            } catch (IOException unread) {
                throw new UncheckedIOException(unread);
            }
        };
    }
}
