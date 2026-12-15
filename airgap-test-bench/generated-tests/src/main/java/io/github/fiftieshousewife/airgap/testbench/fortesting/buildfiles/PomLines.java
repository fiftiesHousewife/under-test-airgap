package io.github.fiftieshousewife.airgap.testbench.fortesting.buildfiles;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A pom.xml with test dependencies added as new lines, each dependency marked as airgap's: before the end of the
// project's own <dependencies>, or in a new <dependencies> before the end of the project where it has none. Only
// the project's own section counts, not one inside dependencyManagement, a plugin or a profile. No line the pom
// has is changed: where the closing tag shares its line with other text, nothing is added.
@SuppressFBWarnings(value = "POTENTIAL_XML_INJECTION",
        justification = "The coordinates are the test bench's own, from its versions file, and the pom is the "
                + "project's")
final class PomLines {

    private static final Pattern TAG = Pattern.compile(
            "<!--.*?-->|<!\\[CDATA\\[.*?]]>|<\\?.*?\\?>|<(/?)([A-Za-z_][\\w.:-]*)[^<>]*?(/?)>", Pattern.DOTALL);
    private static final String DEPENDENCIES = "dependencies";

    private PomLines() {
    }

    // The pom with each dependency added, or null where no line can be added without changing one
    static String added(final String pom, final List<String> needed) {
        final List<String> coordinates = SpringBootManaged.of(pom, needed);
        final int ownEnd = endOf(pom, DEPENDENCIES, 1);
        if (ownEnd >= 0) {
            final int at = lineStartOf(pom, ownEnd);
            return at < 0 ? null : inserted(pom, at, each(coordinates, pom.substring(at, ownEnd)));
        }
        final int at = lineStartOf(pom, endOf(pom, "project", 0));
        return at < 0 ? null
                : inserted(pom, at, "  <dependencies>\n" + each(coordinates, "  ") + "  </dependencies>\n");
    }

    // Whether the project's own dependencies name the artifact
    static boolean has(final String pom, final String artifact) {
        final int start = startOf(pom, DEPENDENCIES, 1);
        final int end = endOf(pom, DEPENDENCIES, 1);
        return start >= 0 && end > start && pom.substring(start, end).contains("<artifactId>" + artifact + "<");
    }

    // at: where a line starts; block: whole lines, which take the pom's own line endings
    private static String inserted(final String pom, final int at, final String block) {
        final String newLine = pom.contains("\r\n") ? "\r\n" : "\n";
        return pom.substring(0, at) + block.replace("\n", newLine) + pom.substring(at);
    }

    // step: one level of the pom's indentation
    private static String each(final List<String> coordinates, final String step) {
        final StringBuilder lines = new StringBuilder();
        for (final String one : coordinates) {
            lines.append(dependency(one, step));
        }
        return lines.toString();
    }

    private static String dependency(final String coordinates, final String step) {
        final String[] part = coordinates.split(":");
        final String indent = step + step;
        return indent + "<dependency> <!-- " + BuildFile.MARK + " -->\n"
                + indent + step + "<groupId>" + part[0] + "</groupId>\n"
                + indent + step + "<artifactId>" + part[1] + "</artifactId>\n"
                + (part.length > 2 ? indent + step + "<version>" + part[2] + "</version>\n" : "")
                + indent + step + "<scope>test</scope>\n"
                + indent + "</dependency>\n";
    }

    // Where the opening tag of the element of this name, at this depth inside the document, ends; or -1
    private static int startOf(final String pom, final String name, final int depth) {
        final Matcher tag = TAG.matcher(pom);
        int open = 0;
        while (tag.find()) {
            if (open == depth && step(tag) > 0 && name.equals(tag.group(2))) {
                return tag.end();
            }
            open += step(tag);
        }
        return -1;
    }

    // Where the closing tag of the element of this name, at this depth inside the document, starts; or -1
    private static int endOf(final String pom, final String name, final int depth) {
        final Matcher tag = TAG.matcher(pom);
        int open = 0;
        while (tag.find()) {
            open += step(tag);
            if (open == depth && step(tag) < 0 && name.equals(tag.group(2))) {
                return tag.start();
            }
        }
        return -1;
    }

    // 1 for an opening tag, -1 for a closing one, 0 for a comment, a self-closing tag or anything else
    private static int step(final MatchResult tag) {
        if (tag.group(2) == null || !tag.group(3).isEmpty()) {
            return 0;
        }
        return tag.group(1).isEmpty() ? 1 : -1;
    }

    // The start of the line a tag is on, where only white space comes before it on that line; or -1
    private static int lineStartOf(final String pom, final int tag) {
        if (tag < 0) {
            return -1;
        }
        final int start = pom.lastIndexOf('\n', tag - 1) + 1;
        return pom.substring(start, tag).trim().isEmpty() ? start : -1;
    }
}
