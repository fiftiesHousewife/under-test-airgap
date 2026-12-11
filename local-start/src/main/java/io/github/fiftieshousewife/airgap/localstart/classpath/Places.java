package io.github.fiftieshousewife.airgap.localstart.classpath;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Where an application's classes and settings come from, read from the command that starts it: each entry of its class
 * path, each jar or war it is given (as a war is given to a servlet container), its project's resources folder, and
 * each web app kept in the project (see WebApps).
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The start's own command and the build's root")
public final class Places {

    private static final Pattern PATH_SEPARATOR = Pattern.compile(Pattern.quote(File.pathSeparator));
    private static final List<String> CLASS_PATH = Arrays.asList("-cp", "-classpath", "--class-path");

    private Places() {
    }

    /**
     * @param command the start's command
     * @param root the build's root
     * @return the folders and archives to read, which exist
     * @throws IOException if the build's root can't be read for its web apps
     */
    public static List<File> of(final List<String> command, final File root) throws IOException {
        final List<File> places = new ArrayList<>();
        for (int at = 1; at < command.size(); at++) {
            final String argument = command.get(at);
            if (CLASS_PATH.contains(command.get(at - 1))) {
                Arrays.stream(PATH_SEPARATOR.split(argument)).map(File::new).forEach(places::add);
            } else if (isArchive(argument)) {
                places.add(new File(argument));
            }
        }
        places.add(new File(root, "src/main/resources"));
        places.addAll(WebApps.under(root));
        places.removeIf(place -> !place.exists());
        return places;
    }

    /**
     * @param command the start's command: java, its options, the class path, the main class, then its arguments
     * @return the main class, or null if the command gives none after its class path
     */
    public static String mainClass(final List<String> command) {
        for (int at = 2; at < command.size(); at++) {
            if (CLASS_PATH.contains(command.get(at - 2))) {
                final String main = command.get(at);
                return main.startsWith("-") ? null : main;
            }
        }
        return null;
    }

    private static boolean isArchive(final String argument) {
        return !argument.startsWith("-") && (argument.endsWith(".jar") || argument.endsWith(".war"));
    }
}
