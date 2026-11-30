package io.github.fiftieshousewife.airgap.gradle;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.gradle.api.Project;

// Where a project's settings file may be: its own testing/airgap.yaml, then each folder's above it up to the build's
// root, nearest first, so every project of a build of several finds the build's file unless it has its own.
final class SettingsFiles {

    private static final String FILE = "testing" + File.separator + "airgap.yaml";

    private SettingsFiles() {
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "The folders come from Gradle's own model of the build being run, only read")
    static List<File> candidates(final Project project) {
        final File root = canonical(project.getRootDir());
        final List<File> files = new ArrayList<>();
        File folder = canonical(project.getProjectDir());
        while (folder != null) {
            files.add(new File(folder, FILE));
            folder = folder.equals(root) || !folder.toPath().startsWith(root.toPath()) ? null : folder.getParentFile();
        }
        return files;
    }

    // The folder with any links resolved, as Gradle gives the root folder, or else as given, made absolute.
    private static File canonical(final File folder) {
        try {
            return folder.getCanonicalFile();
        } catch (IOException unresolved) {
            return folder.getAbsoluteFile();
        }
    }
}
