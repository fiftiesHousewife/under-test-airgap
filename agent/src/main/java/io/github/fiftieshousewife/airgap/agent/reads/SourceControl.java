package io.github.fiftieshousewife.airgap.agent.reads;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Whether a file inside the project would be there on a fresh checkout: git tracks it, or the build makes it (anything
 * under a {@code build}, {@code target}, {@code out}, {@code bin}, {@code .gradle} or {@code node_modules} folder), or
 * it's git's own. The working tree's top is the nearest folder at or above the build's root with a {@code .git}
 * folder, or a {@code .git} file naming one, as a worktree has. With no git, or an index this can't read, every file
 * inside the root counts as there, since nothing tells which aren't. The index is read once, when first needed.
 */
public final class SourceControl {

    private static final List<String> MADE_OR_KEPT_BY_TOOLS = Collections.unmodifiableList(Arrays.asList(
            "build", "target", "out", "bin", ".gradle", "node_modules", ".git"));
    private static final String GIT_FILE_PREFIX = "gitdir:";

    private final List<String> tops;
    private final Path index;
    private volatile Set<String> tracked;
    private volatile boolean read;

    private SourceControl(final File top, final Path index) {
        this.tops = Collections.unmodifiableList(Arrays.asList(withSlash(top.getAbsolutePath()), real(top)));
        this.index = index;
    }

    /**
     * @param root the build's root folder
     * @return the source control of the working tree the root is in, or of the root alone if it's in none
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The build's root, on the engineer's own machine")
    public static SourceControl around(final String root) {
        final File start = new File(root).getAbsoluteFile();
        for (File folder = start; folder != null; folder = folder.getParentFile()) {
            final File git = new File(folder, ".git");
            if (git.isDirectory()) {
                return new SourceControl(folder, new File(git, "index").toPath());
            }
            if (git.isFile()) {
                return new SourceControl(folder, linkedIndex(git));
            }
        }
        return new SourceControl(start, null);
    }

    // A .git file says "gitdir: <folder>", relative to its own folder or absolute.
    private static Path linkedIndex(final File git) {
        try {
            final String text = new String(Files.readAllBytes(git.toPath()), StandardCharsets.UTF_8).trim();
            if (!text.startsWith(GIT_FILE_PREFIX)) {
                return null;
            }
            final Path folder = git.toPath().resolveSibling(text.substring(GIT_FILE_PREFIX.length()).trim());
            return folder.resolve("index");
        } catch (IOException unreadable) {
            return null;
        }
    }

    /**
     * @param absolute a file's absolute path
     * @return whether the file is inside the working tree and would be there on a fresh checkout
     */
    public boolean has(final String absolute) {
        final String relative = relative(absolute.replace('\\', '/'));
        if (relative == null) {
            return false;
        }
        final Set<String> paths = trackedPaths();
        return paths == null || isMadeOrKeptByTools(relative) || paths.contains(relative);
    }

    /**
     * @param absolute a file's absolute path
     * @return whether the file is inside the working tree, there or not
     */
    public boolean contains(final String absolute) {
        return relative(absolute.replace('\\', '/')) != null;
    }

    private String relative(final String path) {
        for (final String top : tops) {
            if (path.startsWith(top)) {
                return path.substring(top.length());
            }
        }
        return null;
    }

    private static boolean isMadeOrKeptByTools(final String relative) {
        for (final String folder : relative.split("/")) {
            if (MADE_OR_KEPT_BY_TOOLS.contains(folder)) {
                return true;
            }
        }
        return false;
    }

    // The tracked paths, or null if there's no index this can read.
    private Set<String> trackedPaths() {
        if (!read) {
            synchronized (this) {
                tracked = index == null ? null : readIndex(index);
                read = true;
            }
        }
        return tracked;
    }

    private static Set<String> readIndex(final Path index) {
        try {
            return GitIndex.paths(Files.readAllBytes(index));
        } catch (IOException unreadable) {
            return null;
        }
    }

    private static String withSlash(final String folder) {
        final String forward = folder.replace('\\', '/');
        return forward.endsWith("/") ? forward : forward + "/";
    }

    private static String real(final File folder) {
        try {
            return withSlash(folder.getCanonicalPath());
        } catch (IOException unreadable) {
            return withSlash(folder.getAbsolutePath());
        }
    }
}
