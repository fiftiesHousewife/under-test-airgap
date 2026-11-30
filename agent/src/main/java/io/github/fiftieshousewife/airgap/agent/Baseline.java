package io.github.fiftieshousewife.airgap.agent;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.settings.NearestFile;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

// The calls a project is already known to make (schema/airgap-baseline.schema.json), in testing/airgap-baseline.json
// beside its settings file, found as the settings file is. With one, a call it lists goes ahead and is reported,
// allowed by the baseline, and anything else is decided as usual: a run is refused only what's new. Each entry is a
// kind and a target as the summary groups it, with the build's root written as $ROOT and the home folder as ~, so
// one file serves every machine. Every run writes one beside its summary, as calls-baseline.json, to commit as the
// project's own once its calls have been looked at.
final class Baseline {

    static final Path FILE = Paths.get("testing", "airgap-baseline.json");
    static final String LOCAL_START = "local-start";
    private static final Set<String> NEVER_LISTED = new HashSet<>(Arrays.asList(Kind.EXIT.getReportName(),
            Kind.FILE_WRITE.getReportName()));
    private static final String ROOT = "$ROOT";
    private static final String HOME = "~";

    private final Set<String> entries;
    private final List<String> roots;
    private final String home;

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The build's root, named by the engineer")
    Baseline(final Set<String> entries, final String root) {
        this.entries = Collections.unmodifiableSet(entries);
        this.roots = Arrays.asList(new File(root).getAbsolutePath(), real(root));
        this.home = System.getProperty("user.home", "/no-home");
    }

    // run: the kind of JVM
    // Returns the project's baseline, or, for a start by the local-start loop, one that lists nothing: the loop stands
    // in for every system a start reaches, so a call the baseline lets go ahead would reach the real one unnoticed
    static Baseline forRun(final String run, final String root) {
        return LOCAL_START.equals(run) ? new Baseline(Collections.<String>emptySet(), root) : find(root);
    }

    // Returns the project's baseline: the nearest above the folder the JVM started in, as the settings file is found,
    // or else the build root's; or one that lists nothing if there is none or it can't be read
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The build's root, named by the engineer")
    static Baseline find(final String root) {
        final Path nearest = NearestFile.of(FILE, System.getProperty("user.dir", "."), root);
        final Path file = nearest == null ? Paths.get(root).resolve(FILE) : nearest;
        final Set<String> entries = new HashSet<>();
        if (Files.isRegularFile(file)) {
            try {
                for (final String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    add(entries, JsonFields.of(withoutSeparator(line.trim())));
                }
            } catch (IOException unreadable) {
                // A baseline that can't be read lists nothing: every call is decided as if there were none.
                entries.clear();
            }
        }
        return new Baseline(entries, root);
    }

    // Each entry is on a line of its own, with a comma after all but the last.
    private static String withoutSeparator(final String line) {
        return line.endsWith(",") ? line.substring(0, line.length() - 1) : line;
    }

    private static void add(final Set<String> entries, final Map<String, String> fields) {
        if (fields.containsKey("kind") && fields.containsKey("target")) {
            entries.add(fields.get("kind") + '\u0000' + fields.get("target"));
        }
    }

    // Whether the baseline lists a call: its kind and its target, grouped and written for every machine
    boolean contains(final Kind kind, final Target target) {
        final String name = kind.getReportName();
        return !entries.isEmpty() && mayBeListed(name)
                && entries.contains(name + '\u0000' + portable(name, target.text()));
    }

    // Returns the baseline file a report's run writes: calls-baseline.json beside calls.jsonl
    static Path fileFor(final Path report) {
        return Summary.beside(report, "-baseline.json");
    }

    // Returns the baseline of a report's calls: each distinct kind and target once, one to a line
    String of(final String report) {
        final Set<String> lines = new TreeSet<>();
        for (final String line : report.split("\n")) {
            final Map<String, String> fields = JsonFields.of(line);
            final String kind = fields.get("kind");
            if (belongs(fields)) {
                lines.add(new Json().field("kind", kind).field("target", portable(kind, fields.get("target")))
                        .toString());
            }
        }
        return "{\"baseline\":[\n" + String.join(",\n", lines) + "\n]}\n";
    }

    // A call belongs in the baseline unless something else allowed it (the settings, a test's own allowance, the
    // machine itself), or it is one nothing may allow: ending the JVM, writing outside the project
    private static boolean belongs(final Map<String, String> fields) {
        final boolean aCall = fields.containsKey("target") && fields.containsKey("outcome");
        return aCall && mayBeListed(fields.get("kind")) && notAllowedOtherwise(fields.get("allowed_by"));
    }

    private static boolean notAllowedOtherwise(final String allowedBy) {
        return allowedBy == null || "baseline".equals(allowedBy);
    }

    private static boolean mayBeListed(final String kind) {
        return kind != null && !NEVER_LISTED.contains(kind);
    }

    // The target as the summary groups it, with the build's root as $ROOT and the home folder as ~
    String portable(final String kind, final String target) {
        final String grouped = Summary.grouped(kind, target);
        for (final String root : roots) {
            if (grouped.startsWith(root + File.separator)) {
                return ROOT + grouped.substring(root.length());
            }
        }
        return grouped.startsWith(home + File.separator) ? HOME + grouped.substring(home.length()) : grouped;
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The build's root, named by the engineer")
    private static String real(final String root) {
        try {
            return new File(root).getCanonicalPath();
        } catch (IOException unreadable) {
            return new File(root).getAbsolutePath();
        }
    }
}
