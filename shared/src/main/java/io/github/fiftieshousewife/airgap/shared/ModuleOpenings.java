package io.github.fiftieshousewife.airgap.shared;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The options that open the JDK's modules to an application, as a build declares them for its own JVMs, such as
 * {@code --add-opens=java.base/java.lang=ALL-UNNAMED} in Gradle's {@code org.gradle.jvmargs} or Maven's
 * {@code .mvn/jvm.config}, added to the start of the application the local-start loop runs. An application on JDK 9
 * or later may need them as much as its build does: without {@code java.lang} open, a JSON library can't read an
 * exception's message, and an error the application would write becomes a bare 500. They are added only where the
 * start's JDK is 9 or later, read from its {@code release} file, as JDK 8 won't start with an option it doesn't know.
 */
public final class ModuleOpenings {

    private static final Pattern OPENING = Pattern.compile(
            "--add-(opens|exports)[= ]([\\w.]+/[\\w.$]+)=(ALL-UNNAMED)");
    private static final Pattern VERSION = Pattern.compile("JAVA_VERSION=\"(\\d+)(?:\\.(\\d+))?");
    private static final int FIRST_WITH_MODULES = 9;

    private ModuleOpenings() {
    }

    /**
     * @param options the JVM options a build declares, as one text
     * @return each option that opens or exports a module's package to the application's classes, written with
     *     {@code =}; one to a named module is left out, as the application's classes are in none
     */
    public static List<String> declared(final String options) {
        final List<String> openings = new ArrayList<>();
        final Matcher opening = OPENING.matcher(options == null ? "" : options);
        while (opening.find()) {
            final String option = String.format(Locale.ROOT, "--add-%s=%s=%s", opening.group(1), opening.group(2),
                    opening.group(3));
            if (!openings.contains(option)) {
                openings.add(option);
            }
        }
        return openings;
    }

    /**
     * @param command the start's command, its java program first
     * @param openings the options to add
     * @return the command with each option it lacks added after its java program, if that program's JDK is 9 or
     *     later; else the command as it is
     */
    public static List<String> added(final List<String> command, final List<String> openings) {
        if (command.isEmpty() || openings.isEmpty() || !withModules(command.get(0))) {
            return command;
        }
        final List<String> started = new ArrayList<>(command.subList(0, 1));
        openings.stream().filter(option -> !command.contains(option)).forEach(started::add);
        started.addAll(command.subList(1, command.size()));
        return started;
    }

    // Whether the JDK of the java program is 9 or later, as its release file gives its version: 1.8.0 is 8
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The java program of the build's own start task")
    static boolean withModules(final String java) {
        final File release = new File(new File(java).getAbsoluteFile().getParentFile().getParentFile(), "release");
        try {
            final Matcher version = VERSION.matcher(release.isFile()
                    ? new String(Files.readAllBytes(release.toPath()), StandardCharsets.UTF_8) : "");
            return version.find() && major(version) >= FIRST_WITH_MODULES;
        } catch (IOException unread) {
            return false;
        }
    }

    private static int major(final Matcher version) {
        final int first = Integer.parseInt(version.group(1));
        return first == 1 && version.group(2) != null ? Integer.parseInt(version.group(2)) : first;
    }
}
