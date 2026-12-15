package io.github.fiftieshousewife.airgap.localstart.fortesting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;

// The project's own dialect rules, in testing/airgap-dialects/<dialect>/ of the project's root, as airgap's driver's
// URL names them: a path from the folder the component runs in, so a module of a larger build finds the root's
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The project's own folder of rules for a dialect")
final class ProjectRules {

    private final File root;
    private final File runsIn;

    ProjectRules(final File root, final File runsIn) {
        this.root = root;
        this.runsIn = runsIn;
    }

    // ";rules=<path>" for a dialect the project keeps rules for, else nothing
    static String option(final ProjectRules rules, final String dialect) {
        if (rules == null) {
            return "";
        }
        final File folder = new File(rules.root, "testing/airgap-dialects/" + dialect);
        return folder.isDirectory() ? ";rules=" + rules.runsIn.getAbsoluteFile().toPath()
                .relativize(folder.getAbsoluteFile().toPath()).toString().replace(File.separatorChar, '/') : "";
    }
}
