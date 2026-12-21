package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import io.github.fiftieshousewife.airgap.agentapi.ReportFiles;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.record.GrowingFile;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The methods of the application's own classes the agent kept for each request the explorer sent, from
 * {@code <report>-entered.jsonl}, each as {@code class.method(descriptor)}, read as the file grows and kept by the
 * request's id, the latest few only. A line not of that form is skipped. Empty when the agent kept none, as it
 * doesn't for an application whose packages the settings don't list.
 */
public final class EnteredRecords {

    static final String FILE = ReportFiles.REPORT.replace(".jsonl", "-entered.jsonl");
    private static final int MOST_KEPT = 8;

    private final GrowingFile entered;
    private final Map<String, List<String>> byRequest = new LinkedHashMap<>();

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
     * @return the methods serving it entered, in the order last entered
     * @throws IOException if the record can't be read
     */
    public List<String> of(final String id) throws IOException {
        for (final String line : entered.gained().split("\n")) {
            final Object request = line.isEmpty() ? null : JsonText.parse(line);
            if (request instanceof Map && ((Map<?, ?>) request).get("methods") instanceof List) {
                keep(String.valueOf(((Map<?, ?>) request).get("id")), (List<?>) ((Map<?, ?>) request).get("methods"));
            }
        }
        return byRequest.getOrDefault(id, Collections.emptyList());
    }

    /**
     * @param record the agent's record of the methods each request entered, read whole, from its first line
     * @param method a method as {@code class.method(descriptor)}, such as an endpoint's handler
     * @return every method entered by the requests recorded entering it; none where there is no record
     * @throws IOException if the record can't be read
     */
    public static Set<String> enteredWith(final Path record, final String method) throws IOException {
        if (!Files.isRegularFile(record)) {
            return Collections.emptySet();
        }
        try (Stream<String> lines = Files.lines(record, StandardCharsets.UTF_8)) {
            return lines.map(EnteredRecords::methodsIn)
                    .filter(methods -> methods.contains(method))
                    .flatMap(List::stream)
                    .collect(Collectors.toSet());
        }
    }

    private static List<String> methodsIn(final String line) {
        final Object request = line.isEmpty() ? null : JsonText.parse(line);
        return request instanceof Map && ((Map<?, ?>) request).get("methods") instanceof List
                ? ((List<?>) ((Map<?, ?>) request).get("methods")).stream()
                        .map(String::valueOf)
                        .collect(Collectors.toList())
                : Collections.emptyList();
    }

    // The latest requests' methods only, the earliest let go first: each holds thousands of names, and only the last
    // try's are asked for
    private void keep(final String id, final List<?> methods) {
        byRequest.remove(id);
        if (byRequest.size() >= MOST_KEPT) {
            byRequest.remove(byRequest.keySet().iterator().next());
        }
        byRequest.put(id, methods.stream().map(String::valueOf).collect(Collectors.toList()));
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
