package io.github.fiftieshousewife.airgap.testbench.fortesting.buildfiles;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.files.TextFiles;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The project's build file with the test dependencies the component written for testing needs: build.gradle.kts,
 * build.gradle or pom.xml, in that order. Each dependency the file doesn't name is added as a new line, marked as
 * airgap's. No line the file has is changed or removed, so a person can take the lines out again by the mark. A
 * dependency the build gets another way, through a version catalog or a parent, isn't seen, and is added as well.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The project's own folder, from the build")
public final class BuildFile {

    static final String MARK = "airgap: added by the test bench, for the component written for testing";
    private static final String[] NAMES = {"build.gradle.kts", "build.gradle", "pom.xml"};

    private BuildFile() {
    }

    /**
     * @param project the project's folder
     * @param coordinates each dependency, as group:artifact:version
     * @param into where the changed file is written: the project's folder to change the build file itself
     * @return a console row saying what was added where, or why nothing was
     * @throws IOException if the build file can't be read or written
     */
    public static String add(final File project, final List<String> coordinates, final File into) throws IOException {
        final File file = in(project);
        if (file == null) {
            return "[-] no build file in " + project + ": " + yourself(coordinates);
        }
        final String text = TextFiles.read(file);
        final List<String> lacking = coordinates.stream().filter(each -> !has(file, text, each))
                .collect(Collectors.toList());
        if (lacking.isEmpty()) {
            return "[=] " + file + " already names the component's test dependencies";
        }
        final String added = isPom(file) ? PomLines.added(text, lacking) : gradle(text, lacking);
        if (added == null) {
            return "[-] no place in " + file + " to add a line without changing one: " + yourself(lacking);
        }
        final File target = target(file, into);
        TextFiles.write(target, added);
        return "[+] " + target + " has these added, each marked as airgap's: " + String.join(", ", lacking);
    }

    // The build file itself where the lines go into the project, else a proposal beside the other files written
    private static File target(final File file, final File into) {
        return into.equals(file.getParentFile()) ? file : new File(into, file.getName() + ".proposed");
    }

    private static String yourself(final List<String> coordinates) {
        return "add these test dependencies yourself: " + String.join(", ", coordinates);
    }

    private static boolean isPom(final File file) {
        return file.getName().endsWith(".xml");
    }

    private static File in(final File project) {
        for (final String name : NAMES) {
            final File file = new File(project, name);
            if (file.isFile()) {
                return file;
            }
        }
        return null;
    }

    private static boolean has(final File file, final String text, final String coordinates) {
        final String[] parts = coordinates.split(":");
        return isPom(file) ? PomLines.has(text, parts[1]) : text.contains(parts[0] + ":" + parts[1]);
    }

    // A dependencies block of its own at the end of the file, which Groovy and Kotlin build files both read
    private static String gradle(final String text, final List<String> coordinates) {
        final String newLine = text.contains("\r\n") ? "\r\n" : "\n";
        final StringBuilder added = new StringBuilder(text);
        added.append(text.endsWith("\n") || text.isEmpty() ? "" : newLine).append(newLine).append("dependencies {")
                .append(newLine);
        for (final String each : coordinates) {
            added.append("    testImplementation(\"").append(each).append("\") // ").append(MARK).append(newLine);
        }
        return added.append('}').append(newLine).toString();
    }
}
