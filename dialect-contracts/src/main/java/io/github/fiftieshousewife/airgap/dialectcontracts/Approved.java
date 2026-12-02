package io.github.fiftieshousewife.airgap.dialectcontracts;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A run's result held against the approved one, a file of lines. What the run made is always written beside the build
 * for a person to read; approving copies it over the approved file. A difference names the lines each has that the
 * other hasn't.
 */
public final class Approved {

    private static final int SHOWN = 40;

    private final Path approved;
    private final Path made;
    private final boolean approving;

    /**
     * @param approved the folder of approved files
     * @param made the folder each run's files are written to
     * @param approving whether this run's files are approved
     */
    public Approved(final Path approved, final Path made, final boolean approving) {
        this.approved = approved;
        this.made = made;
        this.approving = approving;
    }

    /**
     * @param name the file's path in each folder
     * @param lines what the run made
     * @return why it differs from the approved file, or null if it doesn't
     * @throws IOException if a file can't be read or written
     */
    public String check(final String name, final List<String> lines) throws IOException {
        write(made.resolve(name), lines);
        final Path file = approved.resolve(name);
        if (approving) {
            write(file, lines);
            return null;
        }
        if (!Files.isRegularFile(file)) {
            return "nothing approved at " + file + ": read " + made.resolve(name)
                    + ", then run with -PapproveDialectContracts";
        }
        final List<String> expected = Files.readAllLines(file, StandardCharsets.UTF_8);
        return expected.equals(lines) ? null : name + " differs from the approved one, " + file + ", as read in "
                + made.resolve(name) + ":\n" + difference(expected, lines);
    }

    /**
     * @param name the file's path in the approved folder
     * @param lines what to keep there, as a recording, approved by being written
     * @throws IOException if it can't be written
     */
    public void record(final String name, final List<String> lines) throws IOException {
        write(approved.resolve(name), lines);
    }

    /**
     * @param name the file's path in the approved folder
     * @return its lines, or null if there is none
     * @throws IOException if it can't be read
     */
    public List<String> recorded(final String name) throws IOException {
        final Path file = approved.resolve(name);
        return Files.isRegularFile(file) ? Files.readAllLines(file, StandardCharsets.UTF_8) : null;
    }

    private static void write(final Path file, final List<String> lines) throws IOException {
        final Path folder = file.getParent();
        if (folder != null) {
            Files.createDirectories(folder);
        }
        Files.write(file, lines, StandardCharsets.UTF_8);
    }

    static String difference(final List<String> expected, final List<String> actual) {
        final Set<String> was = new HashSet<>(expected);
        final Set<String> is = new HashSet<>(actual);
        final List<String> lines = new ArrayList<>();
        expected.stream().filter(line -> !is.contains(line)).limit(SHOWN).forEach(line -> lines.add("  approved only: "
                + line));
        actual.stream().filter(line -> !was.contains(line)).limit(SHOWN).forEach(line -> lines.add("  now only: "
                + line));
        return lines.isEmpty() ? "  the same lines, in another order" : String.join("\n", lines);
    }
}
