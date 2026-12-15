package io.github.fiftieshousewife.airgap.agentapi;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Set;
import java.util.TreeSet;

/**
 * A baseline file (schema/airgap-baseline.schema.json), as the agent writes one beside each report and reads the
 * project's from testing/airgap-baseline.json: {@code {"baseline":[}, then one {@code {"kind":...,"target":...}} entry
 * to a line, sorted, with a comma after all but the last, then {@code ]}}. Entries are compared as JSON, however the
 * file spaces or orders them. The project's is {@link #COMMITTED}, from its root; a run writes
 * {@link #WRITTEN_BY_A_RUN} beside its report.
 */
public final class BaselineFile {

    public static final String COMMITTED = "testing/airgap-baseline.json";
    public static final String WRITTEN_BY_A_RUN = "calls-baseline.json";

    private BaselineFile() {
    }

    /**
     * @param file a baseline file
     * @return its entries, or none if there is no file
     * @throws IOException if it can't be read as a baseline, so an update never writes over it
     */
    public static Set<String> entries(final File file) throws IOException {
        if (!file.isFile()) {
            return new TreeSet<>();
        }
        try {
            return BaselineEntries.of(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        } catch (IllegalArgumentException wrong) {
            throw new IOException(file + " isn't a baseline the update can read: " + wrong.getMessage(), wrong);
        }
    }

    /**
     * @param file where to write
     * @param entries the entries, written sorted
     * @throws IOException if it can't be written
     */
    public static void write(final File file, final Set<String> entries) throws IOException {
        Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
        final String text = "{\"baseline\":[\n" + String.join(",\n", new TreeSet<>(entries)) + "\n]}\n";
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * @param run a run's report folder
     * @param known the project's entries
     * @return the entries of the run's baseline that the project's doesn't list
     * @throws IOException if the run's baseline can't be read
     */
    public static Set<String> newIn(final File run, final Set<String> known) throws IOException {
        final Set<String> added = entries(new File(run, WRITTEN_BY_A_RUN));
        added.removeAll(known);
        return added;
    }
}
