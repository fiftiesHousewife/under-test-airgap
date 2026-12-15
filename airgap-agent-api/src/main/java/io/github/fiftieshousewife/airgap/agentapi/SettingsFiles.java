package io.github.fiftieshousewife.airgap.agentapi;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Where a project's settings file may be: its own {@code testing/airgap.yaml}, then each folder's above it up to the
 * build's root, nearest first, so every project of a build of several finds the build's file unless it has its own.
 * Folders are given with any links resolved.
 */
public final class SettingsFiles {

    private static final String FILE = "testing" + File.separator + "airgap.yaml";

    private SettingsFiles() {
    }

    /**
     * @param project the project's folder
     * @param root the build's root folder
     * @return each file that may be the project's settings, nearest first
     */
    public static List<File> candidates(final File project, final File root) {
        final File top = canonical(root);
        final List<File> files = new ArrayList<>();
        File folder = canonical(project);
        while (folder != null) {
            files.add(new File(folder, FILE));
            folder = folder.equals(top) || !folder.toPath().startsWith(top.toPath()) ? null : folder.getParentFile();
        }
        return files;
    }

    /**
     * @param project the project's folder
     * @param root the build's root folder
     * @return the nearest settings file there is, or null if no folder has one
     */
    public static File nearest(final File project, final File root) {
        return candidates(project, root).stream().filter(File::isFile).findFirst().orElse(null);
    }

    private static File canonical(final File folder) {
        try {
            return folder.getCanonicalFile();
        } catch (IOException unresolved) {
            return folder.getAbsoluteFile();
        }
    }
}
