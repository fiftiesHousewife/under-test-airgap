package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.stream.Collectors;

/**
 * The places whose compared values the explorer wants the agent to keep for a request, written before the request is
 * sent to {@code <id>.wanted} in the folder of the agent's comparisons, one a line as
 * {@code class.method:line#comparison}, as {@link GateNumbers} numbers them; the agent keeps no values elsewhere.
 */
public final class WantedValues {

    private WantedValues() {
    }

    /**
     * @param records where the agent keeps the comparisons
     * @param id the id the request is to be sent with
     * @param places the places whose values to keep
     * @throws IOException if the file can't be written
     */
    public static void write(final ComparisonRecords records, final String id, final Collection<String> places)
            throws IOException {
        final Path file = records.file(id, ".wanted").toPath();
        Files.createDirectories(records.file(id, "").getAbsoluteFile().getParentFile().toPath());
        Files.write(file, places.stream()
                .sorted()
                .collect(Collectors.toList()), StandardCharsets.UTF_8);
    }
}
