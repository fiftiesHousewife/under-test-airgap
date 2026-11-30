package io.github.fiftieshousewife.airgap.gradle;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Set;
import java.util.TreeSet;

// A baseline file (schema/airgap-baseline.schema.json), as the agent writes one beside each report and reads the
// project's from testing/airgap-baseline.json: {"baseline":[, then one {"kind":...,"target":...} entry to a line,
// sorted, with a comma after all but the last, then ]}. Entries are compared as the agent writes them, line for line.
final class BaselineFile {

    static final String COMMITTED = "testing/airgap-baseline.json";
    static final String WRITTEN_BY_A_RUN = "calls-baseline.json";

    private BaselineFile() {
    }

    // Returns the file's entries, or none if there is no file
    static Set<String> entries(final File file) throws IOException {
        final Set<String> entries = new TreeSet<>();
        if (file.isFile()) {
            for (final String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                final String entry = withoutSeparator(line.trim());
                if (entry.startsWith("{\"kind\"")) {
                    entries.add(entry);
                }
            }
        }
        return entries;
    }

    // Each entry is on a line of its own, with a comma after all but the last.
    private static String withoutSeparator(final String line) {
        return line.endsWith(",") ? line.substring(0, line.length() - 1) : line;
    }

    static void write(final File file, final Set<String> entries) throws IOException {
        Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
        final String text = "{\"baseline\":[\n" + String.join(",\n", new TreeSet<>(entries)) + "\n]}\n";
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    // Returns the entries of a run's baseline that the project's doesn't list
    static Set<String> newIn(final File run, final Set<String> known) throws IOException {
        final Set<String> added = entries(new File(run, WRITTEN_BY_A_RUN));
        added.removeAll(known);
        return added;
    }
}
