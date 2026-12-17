package io.github.fiftieshousewife.airgap.testbench.explore.plan;

import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.EnteredRecords;
import io.github.fiftieshousewife.airgap.testbench.explore.discovery.EntityLookups;
import io.github.fiftieshousewife.airgap.testbench.explore.discovery.ErrorSites;
import io.github.fiftieshousewife.airgap.testbench.explore.discovery.ErrorTypes;
import io.github.fiftieshousewife.airgap.testbench.explore.discovery.PathRules;
import io.github.fiftieshousewife.airgap.testbench.explore.discovery.Summaries;
import io.github.fiftieshousewife.airgap.testbench.explore.discovery.ThrownTypes;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ThrownAt;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The rules a create's code holds, read from the bytecode at a failed try's nearest frames: each method there
 * summarised with the methods it calls (see {@link Summaries}), its error sites the throws and the creation of the
 * items the failure's exception gathers (see {@link ErrorTypes}), and each path read as the rule it breaks (see
 * {@link PathRules}). Each method the try entered that holds an error site itself is read the same way, as the agent
 * kept them (see {@link EnteredRecords}); after a try with no exception kept, with the items gathered by each type
 * they create where they throw (see {@link ThrownTypes}), and each method entered for a constant taken by a place a
 * field holds (see PlacesRead). Only
 * rules on fields the create sends are kept, a field named by the last part of its path where no other field ends the
 * same way.
 */
public final class FrameRules implements BiFunction<Fault, Set<String>, List<Rule>> {

    private static final int MOST_KEPT = 16;
    private static final int MOST_METHODS = 4096;
    private final ClassFiles classes;
    private final Supplier<List<String>> entered;
    private final Map<String, Set<String>> byException = new HashMap<>();
    private final Map<Set<String>, ErrorSites> sites = new HashMap<>();
    private final Map<Set<String>, Summaries> byTypes = new HashMap<>();
    private final Map<String, List<Rule>> placesByMethod = new HashMap<>();
    private final EntityLookups lookups;

    /** @param classes the application's class files */
    public FrameRules(final ClassFiles classes) {
        this(classes, Collections::emptyList);
    }

    /**
     * @param classes the application's class files
     * @param entered the methods the failed try entered, as the agent keeps them; each that holds an error site is
     *     read beside the frames
     */
    public FrameRules(final ClassFiles classes, final Supplier<List<String>> entered) {
        this.classes = classes;
        this.entered = entered;
        this.lookups = new EntityLookups(classes);
    }

    /**
     * @param first rules read after a try
     * @param then more rules read after it
     * @return both, the first's before the second's
     */
    public static BiFunction<Fault, Set<String>, List<Rule>> after(
            final BiFunction<Fault, Set<String>, List<Rule>> first,
            final BiFunction<Fault, Set<String>, List<Rule>> then) {
        return (fault, paths) -> {
            final List<Rule> both = new ArrayList<>(first.apply(fault, paths));
            both.addAll(then.apply(fault, paths));
            return both;
        };
    }

    @Override
    public List<Rule> apply(final Fault fault, final Set<String> paths) {
        final List<Map.Entry<ClassNode, MethodNode>> methods = entered.get().stream().map(classes::entered)
                .filter(Optional::isPresent).map(Optional::get).collect(Collectors.toList());
        final Set<String> types = fault == null ? thrownIn(methods) : typesOf(String.valueOf(fault.getException()));
        final ErrorSites errorSites = bounded(sites).computeIfAbsent(types, ErrorSites::new);
        final Summaries summaries = bounded(byTypes).computeIfAbsent(types, ignored -> new Summaries(classes,
                errorSites));
        final Stream<Rule> atSites = Stream.concat(fault == null ? Stream.empty() : atFrames(fault), methods.stream()
                .filter(method -> !errorSites.in(method.getValue()).isEmpty())).distinct()
                .flatMap(method -> rules(summaries, method));
        return Stream.concat(atSites, methods.stream().flatMap(method -> placesIn(method).stream()))
                .map(rule -> RuleOnPaths.of(rule, paths))
                .filter(Optional::isPresent).map(Optional::get).distinct().collect(Collectors.toList());
    }

    // The rules on constants taken by place a method holds, and on the tables it looks rows up in (see LookupRules),
    // read once for each method
    private List<Rule> placesIn(final Map.Entry<ClassNode, MethodNode> method) {
        if (placesByMethod.size() > MOST_METHODS) {
            placesByMethod.clear();
        }
        return placesByMethod.computeIfAbsent(String.format(Locale.ROOT, "%s.%s%s", method.getKey().name,
                method.getValue().name, method.getValue().desc), ignored -> Stream.concat(PlacesRead.of(classes,
                method), LookupRules.of(lookups, method)).collect(Collectors.toList()));
    }

    private Set<String> typesOf(final String exception) {
        return bounded(byException).computeIfAbsent(exception, named -> ErrorTypes.of(classes, named));
    }

    // The map, emptied once it holds more than a few entries, as each set of error types the entered methods show
    // gets one, and a drive meets many
    private static <K, V> Map<K, V> bounded(final Map<K, V> map) {
        if (map.size() > MOST_KEPT) {
            map.clear();
        }
        return map;
    }

    // With no exception kept, the items gathered by each type an entered method creates where it throws
    private Set<String> thrownIn(final List<Map.Entry<ClassNode, MethodNode>> methods) {
        return methods.stream().flatMap(method -> ThrownTypes.createdWhereThrown(classes, method.getValue())
                .stream())
                .distinct().flatMap(type -> typesOf(type).stream()).collect(Collectors.toCollection(TreeSet::new));
    }

    private Stream<Map.Entry<ClassNode, MethodNode>> atFrames(final Fault fault) {
        return fault.nearFrames().stream().map(ThrownAt::of).flatMap(at -> classes.methodsAt(at).stream());
    }

    private static Stream<Rule> rules(final Summaries summaries, final Map.Entry<ClassNode, MethodNode> method) {
        final PathRules read = new PathRules(String.format(Locale.ROOT, "%s.%s",
                method.getKey().name.replace('/', '.'), method.getValue().name));
        return PathRules.heldEitherWay(summaries.of(method.getKey().name, method.getValue()).getPaths().stream()
                .map(read::of).filter(Optional::isPresent).map(Optional::get).collect(Collectors.toList())).stream();
    }
}
