package io.github.fiftieshousewife.airgap.tools.repochecks;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Fails on a class named in full in Java code, outside an import, a comment or a string, where an import would do. A
 * full name is kept only when another class of the same simple name is imported or named in full in the same file,
 * such as JUnit's {@code Test} beside Gradle's, as Java can't import both.
 */
public final class FullClassNames {

    private static final Pattern FULL = Pattern.compile(
            "\\b(?:java|javax|jakarta|org|com|io|net|lombok|okhttp3)\\.[a-z0-9_.]*\\.([A-Z]\\w*)");
    private static final Pattern STRING = Pattern.compile("\"(?:\\\\.|[^\"\\\\])*\"");
    private static final Pattern IMPORT = Pattern.compile(
            "(?m)^import (?:static )?([\\w.]+\\.([A-Z]\\w*))(?:\\.\\w+)?;");
    private static final Pattern NOT_CODE = Pattern.compile("^\\s*(?:import|package|\\*|//|/\\*)");

    /**
     * @param files the repository's files
     * @return a problem for each line that names a class in full with no clash to explain it
     */
    public List<Problem> check(final RepoFiles files) {
        final List<Problem> problems = new ArrayList<>();
        files.withExtension(".java").stream()
                .filter(file -> files.root().relativize(file).toString().replace('\\', '/').contains("/src/"))
                .forEach(file -> problems.addAll(inFile(file)));
        return problems;
    }

    private static List<Problem> inFile(final Path file) {
        final List<String> lines = lines(file);
        final List<Problem> problems = new ArrayList<>();
        final Map<String, Integer> named = namesIn(lines);
        for (int number = 0; number < lines.size(); number++) {
            final Matcher full = FULL.matcher(code(lines.get(number)));
            while (full.find()) {
                if (named.getOrDefault(full.group(1), 0) < 2) {
                    problems.add(new Problem(file, "line " + (number + 1) + " names " + full.group()
                            + " in full; import it"));
                }
            }
        }
        return problems;
    }

    // How many different classes of each simple name the file imports or names in full in its code
    private static Map<String, Integer> namesIn(final List<String> lines) {
        final Map<String, Set<String>> classes = new HashMap<>();
        final Matcher imported = IMPORT.matcher(String.join("\n", lines));
        while (imported.find()) {
            classes.computeIfAbsent(imported.group(2), ignoredKey -> new HashSet<>()).add(imported.group(1));
        }
        final Matcher full = FULL.matcher(lines.stream().map(FullClassNames::code).collect(Collectors.joining("\n")));
        while (full.find()) {
            classes.computeIfAbsent(full.group(1), ignoredKey -> new HashSet<>()).add(full.group());
        }
        final Map<String, Integer> counts = new HashMap<>();
        classes.forEach((name, each) -> counts.put(name, each.size()));
        return counts;
    }

    // The line without its strings and its comment, or nothing for an import, a package or a comment's line
    private static String code(final String line) {
        if (NOT_CODE.matcher(line).find()) {
            return "";
        }
        final String code = STRING.matcher(line).replaceAll("\"\"");
        final int comment = code.indexOf("//");
        return comment < 0 ? code : code.substring(0, comment);
    }

    private static List<String> lines(final Path file) {
        try {
            return Files.readAllLines(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
