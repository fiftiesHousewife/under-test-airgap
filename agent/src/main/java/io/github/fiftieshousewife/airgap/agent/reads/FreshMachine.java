package io.github.fiftieshousewife.airgap.agent.reads;

import io.github.fiftieshousewife.airgap.agent.text.Ascii;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * What a fresh machine has besides the project: code (classes, jars and native libraries, by their names), the
 * operating system's own files (devices, time zones, fonts, shared libraries and a few files in {@code /etc}), and the
 * folders of the JDK, the build tool's downloads and the class path.
 */
public final class FreshMachine {

    private static final String[] CODE = {".class", ".jar", ".jmod", ".so", ".dylib", ".dll", ".jnilib"};
    private static final String[] SYSTEM = {"/dev/", "/proc/", "/sys/", "/usr/share/", "/usr/lib/", "/usr/lib64/",
        "/lib/", "/system/", "/library/fonts/", "/etc/hosts", "/etc/resolv.conf", "/etc/nsswitch.conf",
        "/etc/localtime", "/etc/timezone", "/etc/os-release", "/etc/ssl/", "/etc/pki/", "/etc/ca-certificates",
        "/etc/mime.types", "/etc/gai.conf", "/etc/host.conf", "/private/etc/hosts", "/private/etc/resolv.conf",
        "/private/etc/localtime", "/var/db/timezone/", "/private/var/db/timezone/", "c:/windows/"};
    private static final String[] BUILD_TOOL_DOWNLOADS = {".gradle/caches", ".gradle/wrapper", ".gradle/jdks",
        ".gradle/native", ".m2/repository", ".m2/wrapper"};

    private FreshMachine() {
    }

    /** @return the JDK's folder, the build tool's downloads and home, and the class path's folders */
    public static List<String> installedFolders() {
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

    /**
     * @param absolute a file's absolute path
     * @return whether it's the operating system's own
     */
    public static boolean isSystems(final String absolute) {
        final String path = Ascii.lowerCase(absolute.replace('\\', '/'));
        for (final String prefix : SYSTEM) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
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
