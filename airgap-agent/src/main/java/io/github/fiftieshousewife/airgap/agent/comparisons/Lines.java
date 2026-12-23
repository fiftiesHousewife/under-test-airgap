package io.github.fiftieshousewife.airgap.agent.comparisons;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import io.github.fiftieshousewife.airgap.agent.TestBenchFiles;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

// The lines appended to the agent's files, and those read from the explorer's, as the agent's own work
final class Lines {

    private static final OwnWork OWN_WORK = Gate.ownWork();

    private Lines() {
    }

    @SuppressWarnings("PMD.AvoidCatchingGenericException") // nothing the agent writes may fail the application
    static void append(final File into, final List<String> lines) {
        OWN_WORK.starts();
        try {
            if (hasFolder(into)) {
                TestBenchFiles.append(into, String.join("\n", lines));
            }
        } catch (IOException | RuntimeException unwritable) {
            // A comparison the agent can't keep is left out: the explorer still has the response and its exception.
        } finally {
            OWN_WORK.ends();
        }
    }

    private static boolean hasFolder(final File file) {
        final File folder = file.getParentFile();
        return folder == null || folder.isDirectory() || folder.mkdirs() || folder.isDirectory();
    }

    // The file's lines, or null where there is no such file or it can't be read
    // The part renamed to the whole file, so the name appears with all of it under it; the whole made empty where there
    // is neither, so the name appears for a request with nothing to keep
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // nothing the agent writes may fail the application
    static void completed(final Path part, final Path whole) {
        OWN_WORK.starts();
        try {
            if (Files.exists(part)) {
                Files.move(part, whole, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } else if (!Files.exists(whole)) {
                final Path folder = whole.getParent();
                if (folder != null) {
                    Files.createDirectories(folder);
                }
                Files.createFile(whole);
            }
        } catch (IOException | RuntimeException unwritable) {
            // A request whose file can't be completed has none: the explorer still has its response.
        } finally {
            OWN_WORK.ends();
        }
    }

    @SuppressWarnings("PMD.AvoidCatchingGenericException") // nothing the agent reads may fail the application
    static List<String> read(final File from) {
        OWN_WORK.starts();
        try {
            return from.isFile() ? Files.readAllLines(from.toPath(), StandardCharsets.UTF_8) : null;
        } catch (IOException | RuntimeException unreadable) {
            return null;
        } finally {
            OWN_WORK.ends();
        }
    }
}
