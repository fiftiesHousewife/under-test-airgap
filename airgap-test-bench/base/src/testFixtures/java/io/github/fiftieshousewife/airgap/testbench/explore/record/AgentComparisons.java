package io.github.fiftieshousewife.airgap.testbench.explore.record;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes comparisons as the agent does, for a test: each place and calling method once, to the table, and each
 * comparison as a line of its request's file. A comparison is given as the agent's place would show it: {@code at},
 * {@code comparison} (0 where left out), {@code kind}, {@code read} and {@code relation}, with its {@code outcome},
 * its {@code values} and {@code among} where kept, and the {@code site}, the call that led to its method, as
 * {@code class.method(descriptor)#call}, where any.
 */
public final class AgentComparisons {

    private static final List<String> PLACE_KEYS = Arrays.asList("at", "comparison", "kind", "read", "relation");
    private final Path folder;
    private final Map<List<Object>, Integer> places = new LinkedHashMap<>();
    private final Map<String, Integer> methods = new LinkedHashMap<>();

    /** @param folder where the agent's report would be */
    public AgentComparisons(final Path folder) {
        this.folder = folder;
    }

    /**
     * @param id the request's id
     * @param comparison the comparison, as the class's Javadoc lists its fields
     * @throws IOException if the files can't be written
     */
    public synchronized void kept(final String id, final Map<String, Object> comparison) throws IOException {
        final Object site = comparison.get("site");
        final String text = String.valueOf(site);
        final List<Object> line = new ArrayList<>(Arrays.asList(place(comparison),
                site == null ? -1 : method(text.substring(0, text.lastIndexOf('#'))),
                site == null ? -1 : Integer.parseInt(text.substring(text.lastIndexOf('#') + 1)),
                comparison.get("outcome")));
        if (comparison.containsKey("values")) {
            line.add(comparison.get("values"));
            line.add(comparison.containsKey("among") ? comparison.get("among") : Collections.emptyList());
        }
        final Path requests = Files.createDirectories(folder.resolve("calls-comparisons"));
        append(requests.resolve(id + ".jsonl"), JsonWriting.of(line));
    }

    /**
     * The request ended: its file is there, empty where it kept no comparison, as the agent completes each request's.
     *
     * @param id the request's id
     * @throws IOException if the file can't be written
     */
    public synchronized void ended(final String id) throws IOException {
        final Path requests = Files.createDirectories(folder.resolve("calls-comparisons"));
        Files.write(requests.resolve(id + ".jsonl"), new byte[0], StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private int place(final Map<String, Object> comparison) throws IOException {
        final List<Object> key = new ArrayList<>();
        PLACE_KEYS.forEach(k -> key.add(k.equals("comparison") ? comparison.getOrDefault(k, 0) : comparison.get(k)));
        final Integer known = places.get(key);
        if (known != null) {
            return known;
        }
        final int number = places.size();
        places.put(key, number);
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("place", number);
        for (int i = 0; i < PLACE_KEYS.size(); i++) {
            if (key.get(i) != null) {
                line.put(PLACE_KEYS.get(i), key.get(i));
            }
        }
        append(folder.resolve("calls-comparison-places.jsonl"), JsonWriting.of(line));
        return number;
    }

    private int method(final String method) throws IOException {
        final Integer known = methods.get(method);
        if (known != null) {
            return known;
        }
        final int number = methods.size();
        methods.put(method, number);
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("method", number);
        line.put("name", method.substring(0, method.indexOf('(')));
        line.put("descriptor", method.substring(method.indexOf('(')));
        line.put("lines", Collections.emptyList());
        append(folder.resolve("calls-comparison-places.jsonl"), JsonWriting.of(line));
        return number;
    }

    private static void append(final Path file, final String line) throws IOException {
        Files.write(file, (line + "\n").getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE,
                StandardOpenOption.APPEND);
    }
}
