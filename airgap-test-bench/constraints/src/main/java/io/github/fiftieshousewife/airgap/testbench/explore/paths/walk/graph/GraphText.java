package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * A handler's graph as text, kept as the graph a walk is expected to read: for each method, a line for its entry and a
 * line for each node, with its place, source line, kind, what it returns or throws, the methods it calls, each
 * edge's condition and the node it leads to, and its catch blocks. One JSON object a line for each method; files of
 * the same form, such as a node found missing and added by hand, are read together.
 */
public final class GraphText {

    private GraphText() {
    }

    /** @return each method's lines, by the method */
    public static Map<String, Set<String>> of(final HandlerGraph g) {
        final Map<String, Set<String>> out = new TreeMap<>();
        g.methods().forEach(m -> out.put(name(m), lines(g.graph(m))));
        return out;
    }

    /** Writes each method's lines, one JSON object a line. */
    public static void write(final Map<String, Set<String>> graph, final Path file) throws IOException {
        Files.write(file, graph.entrySet()
                .stream()
                .map(e -> json(e.getKey(), e.getValue()))
                .collect(Collectors.toList()), StandardCharsets.UTF_8);
    }

    /** @return each method's lines in all the files, a method's lines in several files joined */
    public static Map<String, Set<String>> read(final List<Path> files) throws IOException {
        final Map<String, Set<String>> out = new TreeMap<>();
        for (final Path f : files) {
            Files.readAllLines(f, StandardCharsets.UTF_8)
                    .stream()
                    .map(l -> Values.object(JsonText.parse(l), f.toString()))
                    .forEach(o -> out.computeIfAbsent(Values.text(o, "method", ""), ignored -> new TreeSet<>())
                            .addAll(Values.texts(o, "lines")));
        }
        return out;
    }

    /** @return each line one graph holds and the other doesn't, with its method, the expected graph's first */
    public static List<String> differences(final Map<String, Set<String>> expected,
            final Map<String, Set<String>> actual) {
        final List<String> out = new ArrayList<>(missing("missing", expected, actual));
        out.addAll(missing("not expected", actual, expected));
        return out;
    }

    private static List<String> missing(final String what, final Map<String, Set<String>> from,
            final Map<String, Set<String>> in) {
        final List<String> out = new ArrayList<>();
        from.forEach((m, lines) -> lines.stream()
                .filter(l -> !in.getOrDefault(m, new TreeSet<>()).contains(l))
                .forEach(l -> out.add(String.format(Locale.ROOT, "%s in %s: %s", what, m, l))));
        return out;
    }

    static String name(final MethodRef m) {
        return m.getOwner() + "." + m.getName() + m.getDesc();
    }

    private static Set<String> lines(final MethodGraph g) {
        final Set<String> out = new TreeSet<>();
        out.add("entry " + g.getEntry());
        g.getNodes().forEach(n -> out.add(line(n)));
        return out;
    }

    private static String line(final Node n) {
        final String edges = n.getEdges()
                .stream()
                .map(e -> (e.getWhen() == null ? "" : e.getWhen() + " ") + "-> " + e.getTo())
                .collect(Collectors.joining(", "));
        final String calls = n.getTargets()
                .stream()
                .map(GraphText::name)
                .collect(Collectors.joining(" "));
        return String.format(Locale.ROOT, "%d line %d %s%s%s [%s]%s", n.getAt(), n.getLine(), n.getKind(),
                n.getValue() == null ? "" : " " + n.getValue(), calls.isEmpty() ? "" : " calls " + calls, edges,
                caught(n));
    }

    private static String caught(final Node n) {
        return n.getCatches().isEmpty() ? "" : n.getCatches()
                .stream()
                .map(c -> String.format(Locale.ROOT, "%s -> %d", Objects.toString(c.getType(), "any"), c.getTo()))
                .collect(Collectors.joining(", ", " catches [", "]"));
    }

    private static String json(final String method, final Set<String> lines) {
        final Map<String, Object> out = new LinkedHashMap<>();
        out.put("method", method);
        out.put("lines", new ArrayList<>(lines));
        return JsonWriting.of(out);
    }
}
