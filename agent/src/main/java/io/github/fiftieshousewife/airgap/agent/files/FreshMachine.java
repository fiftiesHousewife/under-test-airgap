package io.github.fiftieshousewife.airgap.agent.files;

import io.github.fiftieshousewife.airgap.agent.text.Ascii;
import io.github.fiftieshousewife.airgap.agent.text.Prefixes;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * What a fresh machine has besides the project: code (classes, jars and native libraries, by their names), the
 * operating system's own files (devices, time zones, fonts, shared libraries and a few files in {@code /etc}), and the
 * folders of the JDK, the build tool's downloads and the class path.
 */
public final class FreshMachine {

    private static final Pattern PATH_SEPARATOR = Pattern.compile(Pattern.quote(File.pathSeparator));
    private static final String[] CODE = {".class", ".jar", ".jmod", ".so", ".dylib", ".dll", ".jnilib"};
    private static final List<String> SYSTEM = Arrays.asList("/dev/", "/proc/", "/sys/", "/usr/share/", "/usr/lib/",
            "/usr/lib64/", "/lib/", "/system/", "/library/fonts/", "/etc/hosts", "/etc/resolv.conf",
            "/etc/nsswitch.conf", "/etc/localtime", "/etc/timezone", "/etc/os-release", "/etc/ssl/", "/etc/pki/",
            "/etc/ca-certificates", "/etc/mime.types", "/etc/gai.conf", "/etc/host.conf", "/private/etc/hosts",
            "/private/etc/resolv.conf", "/private/etc/localtime", "/var/db/timezone/", "/private/var/db/timezone/",
            "c:/windows/");
    private static final String[] BUILD_TOOL_DOWNLOADS = {".gradle/caches", ".gradle/wrapper", ".gradle/jdks",
        ".gradle/native", ".m2/repository", ".m2/wrapper"};

    private FreshMachine() {
    }

    /** @return the JDK's folder, the build tool's downloads and home, and the class path's folders */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The JVM's own class path, from its settings")
    public static List<String> installedFolders() {
        final List<String> folders = new ArrayList<>();
        folders.add(System.getProperty("java.home", "/no-java-home"));
        final String home = System.getProperty("user.home", "/no-home");
        for (final String download : BUILD_TOOL_DOWNLOADS) {
            folders.add(new File(home, download).getPath());
        }
        folders.add(System.getProperty("maven.home", "/no-maven-home"));
        for (final String entry : PATH_SEPARATOR.split(System.getProperty("java.class.path", ""))) {
            if (!entry.isEmpty() && !isCode(entry)) {
                folders.add(new File(entry).getAbsolutePath());
            }
        }
        return folders;
    }

    /**
     * @param absolute a file's absolute path
     * @return whether it's the operating system's own
     */
    public static boolean isSystems(final String absolute) {
        return Prefixes.startsWithAny(Ascii.lowerCase(absolute.replace('\\', '/')), SYSTEM);
    }

    /**
     * @param path a file's path
     * @return whether it's code, by its name: never a secret, and among the JVM's busiest reads
     */
    public static boolean isCode(final String path) {
        final String lower = Ascii.lowerCase(path);
        for (final String extension : CODE) {
            if (lower.endsWith(extension)) {
                return true;
            }
        }
        return false;
    }
}
