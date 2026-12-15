package io.github.fiftieshousewife.airgap.agent.files;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.Decider;
import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.Kind;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import io.github.fiftieshousewife.airgap.agent.ProjectFolders;
import io.github.fiftieshousewife.airgap.agent.Settings;
import io.github.fiftieshousewife.airgap.agent.Target;
import java.io.File;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where file reads come from: {@code FileInputStream}, and {@code RandomAccessFile} and the default file system's
 * channels opened to read. A read goes ahead unreported if the file would be there on a fresh checkout on a fresh
 * machine: in source control (see {@link SourceControl}) or made by the build or this run (or, under the local-start
 * loop, by an earlier start: see {@code EarlierStarts}), the JDK's, the build tool's downloads, code, or the
 * operating system's own. Anything else, such as an untracked {@code .env} or a file in the
 * home folder, is reported, and in {@link io.github.fiftieshousewife.airgap.agent.settings.Mode#REFUSE REFUSE}
 * refused as a missing file unless a {@code file:} entry allows it. The build tool's and the agent's own reads go
 * ahead. Loaded by the bootstrap class loader, like {@link Gate}.
 */
public final class ReadGate {

    private static final OwnWork OWN_WORK = Gate.ownWork();
    private static final Set<String> WRITTEN = ConcurrentHashMap.newKeySet();
    private static volatile ProjectFolders madeOrInstalled;
    private static volatile SourceControl sourceControl;

    private ReadGate() {
    }

    // Opened before the gate, so open whenever the gate is: the build's root is the first project folder.
    public static void open(final Settings settings) {
        final List<String> folders = new ArrayList<>(settings.getProjectFolders());
        sourceControl = SourceControl.around(folders.remove(0));
        folders.addAll(FreshMachine.installedFolders());
        madeOrInstalled = ProjectFolders.of(folders);
        WRITTEN.addAll(EarlierStarts.open(settings));
    }

    // FileInputStream or RandomAccessFile is opening a file to read, by its path as given.
    public static void stream(final String name) {
        final Throwable refusal = refusal(name);
        if (refusal != null) {
            Gate.<RuntimeException>sneakyThrow(refusal);
        }
    }

    // The default file system is opening a channel to read, or copying, moving or linking to a file, which fails
    // with NoSuchFileException when refused.
    static void path(final Path path) {
        final String text = path == null ? null : path.toString();
        final Throwable refusal = refusal(text);
        if (refusal != null) {
            final NoSuchFileException missing = new NoSuchFileException(text, null, why(text, refusal.getMessage()));
            missing.initCause(refusal);
            Gate.<RuntimeException>sneakyThrow(missing);
        }
    }

    // File.renameTo is moving a file, which answers false when refused: true if refused
    static boolean refuses(final File file) {
        return file != null && refusal(file.getPath()) != null;
    }

    // The refusal's reason, without the path java.io's message starts with, since NoSuchFileException names it.
    private static String why(final String path, final String message) {
        final String prefix = path + " (";
        return message.startsWith(prefix) && message.endsWith(")")
                ? message.substring(prefix.length(), message.length() - 1) : message;
    }

    // A file this JVM wrote, by its absolute path: reading it back goes ahead. Folders already counted aren't kept.
    static void noteWritten(final String absolute) {
        final ProjectFolders counted = madeOrInstalled;
        if ((counted == null || !counted.contains(absolute)) && WRITTEN.add(absolute)) {
            EarlierStarts.note(absolute);
        }
    }

    private static Throwable refusal(final String path) {
        Gate.stopIfProbing(Kind.FILE_READ);
        final Decider current = Gate.currentDecider();
        if (current == null || isLeftAlone(path)) {
            return null;
        }
        final String absolute = toDecide(current, path);
        return absolute == null ? null : Gate.refusal(Kind.FILE_READ, Target.ofFile(absolute));
    }

    // While the agent itself is deciding, and for code, which is never a secret.
    private static boolean isLeftAlone(final String path) {
        return Gate.isDeciding() || path == null || FreshMachine.isCode(path);
    }

    // The read's absolute path, or null if it goes ahead: worked out with the gate closed to the agent's own work,
    // since reading git's index and the stack read files too.
    private static String toDecide(final Decider current, final String path) {
        OWN_WORK.starts();
        try {
            final String absolute = ProjectFolders.absolute(path);
            return wouldBeThere(absolute) || isMissing(absolute)
                    || OwnCalls.isOwnCall(current, new Throwable().getStackTrace()) ? null : absolute;
        } finally {
            OWN_WORK.ends();
        }
    }

    // A file that isn't there fails to open as it would on a fresh machine, so there's nothing to refuse or report:
    // the JDK looks for ~/.java.policy whenever it sets up its security policy, say.
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "The path the code under test opens, only looked at")
    private static boolean isMissing(final String absolute) {
        return !new File(absolute).exists();
    }

    // Whether the file would be there on a fresh checkout on a fresh machine.
    static boolean wouldBeThere(final String absolute) {
        return FreshMachine.isSystems(absolute) || madeOrInstalled.contains(absolute) || WRITTEN.contains(absolute)
                || sourceControl.has(absolute);
    }
}
