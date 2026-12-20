package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.Summary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.KnownValues;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.classes.Hierarchy;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.classes.JdkTypes;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.StaticField;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Unknown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.json.JsonCalls;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

/**
 * Each method's summary, read once: the ways to error sites in it and in the methods it calls, lifted into its own
 * terms, and the value it returns. A method the class path doesn't hold, an abstract one, one already being read
 * further up the calls, and one deeper than 16 calls has an empty summary. Each limit reached is kept, so a run can
 * report where rules may have been missed.
 */
public final class Summaries {

    static final int MOST_DEPTH = 16;
    private final ClassFiles classes;
    private final Targets targets;
    private final Set<String> errorTypes;
    private final Hierarchy hierarchy;
    private final StaticValues statics = new StaticValues(this);
    private final Map<String, Summary> read = new HashMap<>();
    private final Set<String> reading = new HashSet<>();
    private final Set<String> limitsReached = new TreeSet<>();

    /**
     * @param classes the application's classes
     * @param hierarchy their hierarchy, to find each implementation a call on an interface or abstract method may run
     */
    public Summaries(final ClassFiles classes, final Hierarchy hierarchy) {
        this.classes = classes;
        this.targets = new Targets(classes, hierarchy);
        this.errorTypes = hierarchy.getErrorTypes();
        this.hierarchy = hierarchy;
    }

    /**
     * @param owner the internal name of the method's class
     * @param name the method's name
     * @param descriptor its parameter and return types, which tell overloads apart, such as {@code (II)V}
     * @return its summary
     * @throws AnalyzerException if a method's bytecode can't be analysed
     */
    public Summary of(final String owner, final String name, final String descriptor) throws AnalyzerException {
        final Called entry = new Called(owner, name, descriptor);
        targets.chooseBy(RequestConstants.of(classes, entry));
        return of(entry, 0);
    }

    Summary of(final Called called, final int depth) throws AnalyzerException {
        final String key = called.toString();
        final Summary known = read.get(key);
        if (known != null) {
            return known;
        }
        if (tooDeep(key, depth) || !reading.add(key)) {
            return empty();
        }
        try {
            final Summary summary = summaryOf(called, depth);
            read.put(key, summary);
            return summary;
        } finally {
            reading.remove(key);
        }
    }

    private boolean tooDeep(final String key, final int depth) {
        if (depth > MOST_DEPTH) {
            limitReached(String.format(Locale.ROOT, "%s: deeper than %d calls, not read", key, MOST_DEPTH));
        }
        return depth > MOST_DEPTH;
    }

    /** @return each limit the reading reached, such as a method deeper than 16 calls, in order */
    public Set<String> getLimitsReached() {
        return Collections.unmodifiableSet(limitsReached);
    }

    void limitReached(final String limit) {
        limitsReached.add(limit);
    }

    String superclassOf(final String type) {
        return classes.named(type).map(node -> node.superName).orElseGet(() -> JdkTypes.superclassOf(type));
    }

    // What a call in a method this deep returns: a read of the request's JSON, or what the method it runs returns
    KnownValues knownValues(final int depth) {
        return knownValues(depth, 0);
    }

    // Known values where the calls being read are already inside that many calls' returned values (see Returned)
    KnownValues knownValues(final int depth, final int inlined) {
        return new JsonCalls().or(new Returned(this, depth, inlined));
    }

    Set<String> getErrorTypes() {
        return errorTypes;
    }

    Site coded(final Site site) {
        return hierarchy.coded(site);
    }

    Optional<MethodNode> methodOf(final Called called) {
        return targets.method(called);
    }

    Optional<Expression> staticValue(final StaticField field) {
        return statics.of(field);
    }

    List<Called> targetsOf(final Called called) {
        return targets.of(called);
    }

    private Summary summaryOf(final Called called, final int depth) throws AnalyzerException {
        final Optional<MethodNode> method = targets.method(called);
        if (!method.isPresent()) {
            return empty();
        }
        final MethodConditions conditions = MethodConditions.of(called.getOwner(), method.get(), knownValues(depth));
        return new MethodWalk(this, conditions, depth).summary();
    }

    private static Summary empty() {
        return Summary.builder().returned(new Unknown(String.format(Locale.ROOT, "not read"))).build();
    }
}
