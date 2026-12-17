package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.referencedata.EnumTests;
import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origin;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

/**
 * Each method's {@link Summary}, read once: its own error sites' paths, and each path of a method it calls lifted to
 * its own terms, behind the checks on its way to the call. A lambda is read where it is made. Calls are followed
 * through the application's classes and its libraries', six deep; a call back into a method being read adds nothing.
 * A path keeps its four nearest checks of a value traced back, which its rule is read from. A method that can't be
 * analysed has no paths.
 */
public final class Summaries {

    private static final int MOST_DEPTH = 6;
    private static final int MOST_PATHS = 1000;
    private static final int MOST_WAYS_TO_A_CALL = 3;
    private static final int NEAREST_CHECKS = 4;
    private final ClassFiles classes;
    private final Callees callees;
    private final ErrorSites sites;
    private final Map<String, Summary> read = new HashMap<>();
    private final Deque<String> reading = new ArrayDeque<>();

    /**
     * @param classes the application's class files
     * @param sites what an error site is in its code
     */
    public Summaries(final ClassFiles classes, final ErrorSites sites) {
        this.classes = classes;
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
            final List<Integer> errors = sites.in(method);
            final MethodPaths paths = new MethodPaths(owner, method, errors);
            final Set<List<Check>> found = new LinkedHashSet<>();
            errors.forEach(site -> found.addAll(paths.to(site)));
            found.addAll(lifted(paths, method));
            final OwnStores own = new OwnStores(paths.conditions().valueOrigins(), method);
            return Summary.builder().paths(found.stream()
                    .map(Summaries::nearest)
                    .map(this::withTests)
                    .distinct()
                    .limit(MOST_PATHS)
                    .collect(Collectors.toList()))
                    .returnsThis(own.returnsThis()).stores(own.stores()).build();
        } catch (AnalyzerException unreadable) {
            return Summary.NONE;
        }
    }

    private List<List<Check>> lifted(final MethodPaths paths, final MethodNode method) {
        final Lifting lifting = new Lifting(paths.conditions().valueOrigins(), this::ofCall);
        final List<List<Check>> found = new ArrayList<>();
        StreamSupport.stream(method.instructions.spliterator(), false).forEach(at -> CallSite.of(at)
                .ifPresent(site -> ofCall(at).ifPresent(summary -> {
                    final List<List<Check>> before = paths.to(method.instructions.indexOf(at)).stream()
                            .limit(MOST_WAYS_TO_A_CALL).collect(Collectors.toList());
                    summary.getPaths().forEach(path -> before.forEach(way -> {
                        final List<Check> joined = new ArrayList<>(lifting.lift(path, site));
                        joined.addAll(way);
                        found.add(joined);
                    }));
                })));
        return found;
    }

    // A path's nearest checks of a value traced back, the ones its rule and the rule's condition are read from, after
    // its nearest check of all where that one is of a value not traced, so the failure is seen to be that check's
    private static List<Check> nearest(final List<Check> path) {
        final List<Check> kept = new ArrayList<>();
        path.stream().limit(1).filter(check -> !check.isTraced()).forEach(kept::add);
        path.stream().filter(Check::isTraced).limit(NEAREST_CHECKS).forEach(kept::add);
        return kept;
    }

    // Each enum's own test a path's checks call, read from its class as the constants it is true for
    private List<Check> withTests(final List<Check> path) {
        return path.stream()
                .map(check -> new Check(withTest(check.getLeft()), check.getOperator(), withTest(check.getRight())))
                .collect(Collectors.toList());
    }

    private Origin withTest(final Origin value) {
        if (value.getTest() == null || value.getTrueFor() != null) {
            return value;
        }
        final int dot = value.getTest().indexOf('.');
        return EnumTests.trueFor(classes, value.getTest().substring(0, dot), value.getTest().substring(dot + 1))
                .map(constants -> value.toBuilder().trueFor(constants).build())
                .orElse(value);
    }

    private Optional<Summary> ofCall(final AbstractInsnNode at) {
        return callees.of(at).map(callee -> of(callee.getKey(), callee.getValue()));
    }
}
