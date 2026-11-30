package io.github.fiftieshousewife.airgap.agent;

import io.github.fiftieshousewife.airgap.agent.reads.SourceControl;
import io.github.fiftieshousewife.airgap.agent.text.Ascii;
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
 * machine: in source control (see {@link SourceControl}) or made by the build or this run, the JDK's, the build tool's
 * downloads, code, or the operating system's own. Anything else, such as an untracked {@code .env} or a file in the
 * home folder, is reported, and in {@link Mode#REFUSE} refused as a missing file unless a {@code file:} entry allows
 * it. The build tool's and the agent's own reads go ahead. Loaded by the bootstrap class loader, like {@link Gate}.
 */
public final class ReadGate {

    private static final String[] CODE = {".class", ".jar", ".jmod", ".so", ".dylib", ".dll", ".jnilib"};
    private static final String[] SYSTEM = {"/dev/", "/proc/", "/sys/", "/usr/share/", "/usr/lib/", "/usr/lib64/",
        "/lib/", "/system/", "/library/fonts/", "/etc/hosts", "/etc/resolv.conf", "/etc/nsswitch.conf",
        "/etc/localtime", "/etc/timezone", "/etc/os-release", "/etc/ssl/", "/etc/pki/", "/etc/ca-certificates",
        "/etc/mime.types", "/etc/gai.conf", "/etc/host.conf", "/private/etc/hosts", "/private/etc/resolv.conf",
        "/private/etc/localtime", "/var/db/timezone/", "/private/var/db/timezone/", "c:/windows/"};
    private static final String[] BUILD_TOOL_DOWNLOADS = {".gradle/caches", ".gradle/wrapper", ".gradle/jdks",
        ".gradle/native", ".m2/repository", ".m2/wrapper"};
    private static final Set<String> WRITTEN = ConcurrentHashMap.newKeySet();
    private static volatile ProjectFolders madeOrInstalled;
    private static volatile SourceControl sourceControl;

    private ReadGate() {
    }

    // Opened before the gate, so open whenever the gate is: the build's root is the first project folder.
    static void open(final Settings settings) {
        final List<String> folders = new ArrayList<>(settings.getProjectFolders());
        sourceControl = SourceControl.around(folders.remove(0));
        folders.addAll(installed());
        madeOrInstalled = ProjectFolders.of(folders);
    }

    // The JDK, the build tool's downloads and home, and the class path's folders.
    private static List<String> installed() {
        final List<String> folders = new ArrayList<>();
        folders.add(System.getProperty("java.home", "/no-java-home"));
        final String home = System.getProperty("user.home", "/no-home");
        for (final String download : BUILD_TOOL_DOWNLOADS) {
            folders.add(new File(home, download).getPath());
        }
        folders.add(System.getProperty("maven.home", "/no-maven-home"));
        for (final String entry : System.getProperty("java.class.path", "").split(File.pathSeparator)) {
            if (!entry.isEmpty() && !isCode(entry)) {
                folders.add(new File(entry).getAbsolutePath());
            }
        }
        return folders;
    }

    /** {@code FileInputStream} or {@code RandomAccessFile} is opening a file to read, by its path as given. */
    public static void stream(final String name) {
        final Throwable refusal = refusal(name);
        if (refusal != null) {
            Gate.<RuntimeException>sneakyThrow(refusal);
        }
    }

    // The default file system is opening a channel to read, which fails with NoSuchFileException when refused.
    static void path(final Path path) {
        final String text = path == null ? null : path.toString();
        final Throwable refusal = refusal(text);
        if (refusal != null) {
            final NoSuchFileException missing = new NoSuchFileException(text, null, why(text, refusal.getMessage()));
            missing.initCause(refusal);
            Gate.<RuntimeException>sneakyThrow(missing);
        }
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
        if (counted == null || !counted.contains(absolute)) {
            WRITTEN.add(absolute);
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
        return Gate.DECIDING.get() != null || path == null || isCode(path);
    }

    // The read's absolute path, or null if it goes ahead: worked out with the gate closed to the agent's own work,
    // since reading git's index and the stack read files too.
    private static String toDecide(final Decider current, final String path) {
        Gate.DECIDING.set(Boolean.TRUE);
        try {
            final String absolute = ProjectFolders.absolute(path);
            return wouldBeThere(absolute) || FileGate.isOwnCall(current, new Throwable().getStackTrace()) ? null
                    : absolute;
        } finally {
            Gate.DECIDING.remove();
        }
    }

    // Whether the file would be there on a fresh checkout on a fresh machine.
    static boolean wouldBeThere(final String absolute) {
        return isSystems(absolute) || madeOrInstalled.contains(absolute) || WRITTEN.contains(absolute)
                || sourceControl.has(absolute);
    }

    private static boolean isSystems(final String absolute) {
        final String path = Ascii.lowerCase(absolute.replace('\\', '/'));
        for (final String prefix : SYSTEM) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCode(final String path) {
        final String lower = Ascii.lowerCase(path);
        for (final String extension : CODE) {
            if (lower.endsWith(extension)) {
                return true;
            }
        }
        return false;
    }
}
