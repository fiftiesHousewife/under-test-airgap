package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.StreamSupport;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

/**
 * Each method's {@link Summary}, read once: its own error sites' paths, and each path of a method it calls lifted to
 * its own terms, behind the checks on its way to the call. Calls are followed through the application's classes and
 * its libraries', four deep; a call back into a method being read adds nothing. A method that can't be analysed has
 * no paths.
 */
public final class Summaries {

    private static final int MOST_DEPTH = 4;
    private static final int MOST_PATHS = 200;
    private final Callees callees;
    private final ErrorSites sites;
    private final Map<String, Summary> read = new HashMap<>();
    private final Deque<String> reading = new ArrayDeque<>();

    /**
     * @param classes the application's class files
     * @param sites what an error site is in its code
     */
    public Summaries(final ClassFiles classes, final ErrorSites sites) {
        this.callees = new Callees(classes);
        this.sites = sites;
    }

    /**
     * @param owner the internal name of the method's class
     * @param method the method, with its code
     * @return its summary
     */
    public Summary of(final String owner, final MethodNode method) {
        final String key = owner + '.' + method.name + method.desc;
        final Summary known = read.get(key);
        if (known != null || reading.contains(key) || reading.size() >= MOST_DEPTH) {
            return known == null ? Summary.NONE : known;
        }
        reading.push(key);
        try {
            final Summary summary = summarised(owner, method);
            read.put(key, summary);
            return summary;
        } finally {
            reading.pop();
        }
    }

    private Summary summarised(final String owner, final MethodNode method) {
        try {
            final MethodPaths paths = new MethodPaths(owner, method);
            final List<List<Check>> found = new ArrayList<>();
            sites.in(method).forEach(site -> found.addAll(paths.to(site)));
            found.addAll(lifted(paths, method));
            final OwnStores own = new OwnStores(paths.conditions().valueOrigins(), method);
            return Summary.builder().paths(found.subList(0, Math.min(found.size(), MOST_PATHS)))
                    .returnsThis(own.returnsThis()).stores(own.stores()).build();
        } catch (AnalyzerException unreadable) {
            return Summary.NONE;
        }
    }

    private List<List<Check>> lifted(final MethodPaths paths, final MethodNode method) {
        final Lifting lifting = new Lifting(paths.conditions().valueOrigins(), this::ofCall);
        final List<List<Check>> found = new ArrayList<>();
        StreamSupport.stream(method.instructions.spliterator(), false).filter(MethodInsnNode.class::isInstance)
                .map(MethodInsnNode.class::cast).forEach(call -> ofCall(call).ifPresent(summary -> {
                    final List<List<Check>> before = paths.to(method.instructions.indexOf(call));
                    summary.getPaths().forEach(path -> before.forEach(way -> {
                        final List<Check> joined = new ArrayList<>(lifting.lift(path, call));
                        joined.addAll(way);
                        found.add(joined);
                    }));
                }));
        return found;
    }

    private Optional<Summary> ofCall(final MethodInsnNode call) {
        return callees.of(call).map(callee -> of(callee.getKey(), callee.getValue()));
    }
}
