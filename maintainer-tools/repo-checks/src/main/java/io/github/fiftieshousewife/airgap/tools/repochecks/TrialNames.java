package io.github.fiftieshousewife.airgap.tools.repochecks;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Fails on the name of an application tried with airgap, from {@value #LIST}, where users and code read it: each
 * module's main and test sources, the skills and their evals, the guides, the README and the schemas. Other source
 * sets are left out: the agent's own tests write files there that aren't in source control, which the agent blocks
 * reading. A line of the list may end with {@code except} and the folders where the name may appear, such as a
 * corpus taken from the application with its licence. A repo without the list has nothing to check.
 */
public final class TrialNames {

    static final String LIST = "maintainer-tools/repo-checks/trial-applications.txt";
    private static final List<String> ALSO_READ = List.of(".github/skills/", ".github/evals/", "docs/guides/",
            "README.md", "schema/");

    /**
     * @param files the repository's files
     * @return a problem for each file that names a tried application
     */
    public List<Problem> check(final RepoFiles files) {
        final List<Name> names = names(files.root().resolve(LIST));
        final List<Problem> problems = new ArrayList<>();
        files.withExtension(".java", ".kts", ".md", ".txt", ".case", ".lex", ".sql", ".json", ".yaml", ".yml",
                ".properties", ".sh", ".xml", ".html", ".gradle", ".groovy").stream()
                .filter(file -> isRead(files.root().relativize(file)))
                .forEach(file -> named(file, files.root().relativize(file), names).forEach(name -> problems.add(
                        new Problem(file, "names " + name + ", a tried application; name it only in the commit"
                                + " and the backlog's notes"))));
        return problems;
    }

    private static boolean isRead(final Path relative) {
        final String path = relative.toString().replace('\\', '/');
        return path.contains("/src/main/") || path.contains("/src/test/")
                || ALSO_READ.stream().anyMatch(place -> path.startsWith(place) && !path.equals(LIST));
    }

    private static List<String> named(final Path file, final Path relative, final List<Name> names) {
        final String text = read(file).toLowerCase(Locale.ROOT);
        final String path = relative.toString().replace('\\', '/');
        return names.stream().filter(name -> name.except().stream().noneMatch(path::startsWith))
                .map(Name::name).filter(name -> text.contains(name.toLowerCase(Locale.ROOT))).toList();
    }

    private static List<Name> names(final Path list) {
        if (!Files.isRegularFile(list)) {
            return List.of();
        }
        return read(list).lines().map(String::trim).filter(line -> !line.isEmpty() && !line.startsWith("#"))
                .map(Name::of).toList();
    }

    // An application's name, and the folders where it may appear
    private record Name(String name, List<String> except) {

        static Name of(final String line) {
            final String[] parts = line.split("\\s+except\\s+", 2);
            return new Name(parts[0].trim(), parts.length == 1 ? List.of() : List.of(parts[1].trim().split("\\s+")));
        }
    }

    private static String read(final Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
