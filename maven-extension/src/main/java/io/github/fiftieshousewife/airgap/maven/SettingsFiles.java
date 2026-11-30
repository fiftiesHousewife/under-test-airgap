package io.github.fiftieshousewife.airgap.maven;

import java.io.File;
import java.io.IOException;

// A module's settings file: its own testing/airgap.yaml, or else the nearest folder's above it up to the build's root,
// so every module of a build of several finds the build's file unless it has its own. Folders are compared with any
// links resolved.
final class SettingsFiles {

    private static final String FILE = "testing" + File.separator + "airgap.yaml";

    private SettingsFiles() {
    }

    // Returns the file, or null if no folder has one
    static File nearest(final File module, final File root) {
        final File top = canonical(root);
        File folder = module.getAbsoluteFile();
        while (folder != null) {
            final File file = new File(folder, FILE);
            if (file.isFile()) {
                return file;
            }
            final File here = canonical(folder);
            folder = here.equals(top) || !here.toPath().startsWith(top.toPath()) ? null : folder.getParentFile();
        }
        return null;
    }

    private static File canonical(final File folder) {
        try {
            return folder.getCanonicalFile();
        } catch (IOException unresolved) {
            return folder.getAbsoluteFile();
        }
    }
}
