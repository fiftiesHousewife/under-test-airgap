package io.github.fiftieshousewife.airgap.maven;

import io.github.fiftieshousewife.airgap.agentapi.BaselineFile;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

// What a build's runs reached that the build's baseline (testing/airgap-baseline.json at its root) doesn't list, and,
// with -Dairgap.baseline=update, the baseline with those calls added, starting it if there is none. A run stops at the
// first call it refuses, so a baseline is built over several rounds, each letting the calls added before it go ahead.
final class BaselineReports {

    private BaselineReports() {
    }

    // runs: each run's report folder, beside its calls-baseline.json
    // baseline: the build's baseline, which may not be there
    // update: whether to add the runs' calls to it
    // Returns the lines to log: none when nothing is new, or when there is no baseline and nothing to update
    static List<String> of(final List<File> runs, final File baseline, final boolean update) throws IOException {
        final Set<String> known = BaselineFile.entries(baseline);
        final Set<String> added = new TreeSet<>();
        for (final File run : runs) {
            added.addAll(BaselineFile.newIn(run, known));
        }
        final List<String> lines = new ArrayList<>();
        if (!isWorthSaying(added, baseline, update)) {
            return lines;
        }
        lines.add(update ? added(baseline, known, added) : "airgap: " + added.size() + " calls aren't in the baseline "
                + baseline + ", so they were refused or only reported; with -Dairgap.baseline=update the build adds"
                + " them to it:");
        added.forEach(entry -> lines.add("  " + entry));
        return lines;
    }

    // Something is new, and there's a baseline to compare with, or one to start.
    private static boolean isWorthSaying(final Set<String> added, final File baseline, final boolean update) {
        return !added.isEmpty() && (update || baseline.isFile());
    }

    // Adds the calls to the baseline, and returns the line saying so.
    private static String added(final File baseline, final Set<String> known, final Set<String> added)
            throws IOException {
        final Set<String> all = new TreeSet<>(known);
        all.addAll(added);
        BaselineFile.write(baseline, all);
        return "airgap: added " + added.size() + " calls to the baseline " + baseline
                + "; look through them before committing it, since the next run lets them go ahead:";
    }
}
