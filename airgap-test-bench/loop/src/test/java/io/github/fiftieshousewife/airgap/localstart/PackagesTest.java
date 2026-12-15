package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

// The loop's packages depend on each other one way only: a package never reaches itself through those it imports, so
// each can be read, tested and moved on its own, and duplication has nowhere to hide behind a cycle. The main package
// drives the loop and may use every other; settings, starting, classpath and files are used by the rest.
class PackagesTest {

    private static final Path SOURCES = Paths.get("src/main/java/io/github/fiftieshousewife/airgap/localstart");
    private static final Pattern IMPORT = Pattern.compile(
            "^import io\\.github\\.fiftieshousewife\\.airgap\\.localstart\\.((?:[a-z]+\\.)*)[A-Z]\\w*;",
            Pattern.MULTILINE);

    private static String packageOf(final Path file) {
        final Path folder = SOURCES.relativize(file.getParent());
        return folder.toString().isEmpty() ? "(main)" : folder.toString().replace('/', '.').replace('\\', '.');
    }

    private static Map<String, Set<String>> imports() throws IOException {
        final Map<String, Set<String>> graph = new TreeMap<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            final List<Path> sources = files.filter(each -> each.toString().endsWith(".java"))
                    .collect(Collectors.toList());
            for (final Path file : sources) {
                graph.computeIfAbsent(packageOf(file), ignoredName -> new TreeSet<>()).addAll(importedBy(file));
            }
        }
        return graph;
    }

    // The other packages a file imports from
    private static Set<String> importedBy(final Path file) throws IOException {
        final Set<String> packages = new TreeSet<>();
        final Matcher imported = IMPORT.matcher(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
        while (imported.find()) {
            final String found = imported.group(1);
            packages.add(found.isEmpty() ? "(main)" : found.substring(0, found.length() - 1));
        }
        packages.remove(packageOf(file));
        return packages;
    }

    // Every package reached from those given, through the packages each imports
    private static Set<String> reached(final Map<String, Set<String>> graph, final Set<String> from) {
        final Set<String> seen = new HashSet<>();
        final List<String> next = new ArrayList<>(from);
        while (!next.isEmpty()) {
            final String each = next.remove(next.size() - 1);
            if (seen.add(each)) {
                next.addAll(graph.getOrDefault(each, new TreeSet<>()));
            }
        }
        return seen;
    }

    // Each package that reaches itself through the packages it imports
    private static List<String> inCycles(final Map<String, Set<String>> graph) {
        return graph.entrySet().stream().filter(each -> reached(graph, each.getValue()).contains(each.getKey()))
                .map(each -> each.getKey() + " -> " + each.getValue()).collect(Collectors.toList());
    }

    @Test
    void noPackageReachesItself() throws IOException {
        assertThat(inCycles(imports())).isEmpty();
    }
}
