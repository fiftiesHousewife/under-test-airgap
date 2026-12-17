package io.github.fiftieshousewife.airgap.testbench.explore.plan;

import io.github.fiftieshousewife.airgap.testbench.explore.discovery.ErrorSites;
import io.github.fiftieshousewife.airgap.testbench.explore.discovery.ErrorTypes;
import io.github.fiftieshousewife.airgap.testbench.explore.discovery.PathRules;
import io.github.fiftieshousewife.airgap.testbench.explore.discovery.Summaries;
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
import java.util.function.BiFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The rules a create's code holds, read from the bytecode at a failed try's nearest frames: each method there
 * summarised with the methods it calls (see {@link Summaries}), its error sites the throws and the creation of the
 * items the failure's exception gathers (see {@link ErrorTypes}), and each path read as the rule it breaks (see
 * {@link PathRules}). Only rules on fields the create sends are kept, a field named by the last part of its path where
 * no other field ends the same way.
 */
public final class FrameRules implements BiFunction<Fault, Set<String>, List<Rule>> {

    private final ClassFiles classes;
    private final Map<String, Summaries> byException = new HashMap<>();

    /** @param classes the application's class files */
    public FrameRules(final ClassFiles classes) {
        this.classes = classes;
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
        if (fault == null) {
            return Collections.emptyList();
        }
        final Summaries summaries = byException.computeIfAbsent(String.valueOf(fault.getException()),
                exception -> new Summaries(classes, new ErrorSites(ErrorTypes.of(classes, exception))));
        return fault.nearFrames().stream().map(ThrownAt::of).flatMap(at -> classes.methodsAt(at).stream())
                .flatMap(method -> rules(summaries, method)).map(rule -> onPaths(rule, paths))
                .filter(Optional::isPresent).map(Optional::get).distinct().collect(Collectors.toList());
    }

    private static Stream<Rule> rules(final Summaries summaries, final Map.Entry<ClassNode, MethodNode> method) {
        final PathRules read = new PathRules(String.format(Locale.ROOT, "%s.%s",
                method.getKey().name.replace('/', '.'), method.getValue().name));
        return summaries.of(method.getKey().name, method.getValue()).getPaths().stream().map(read::of)
                .filter(Optional::isPresent).map(Optional::get);
    }

    private static Optional<Rule> onPaths(final Rule rule, final Set<String> paths) {
        if (paths.contains(rule.getPath())) {
            return Optional.of(rule);
        }
        final List<String> ending = paths.stream().filter(path -> lastPart(path).equals(rule.getPath()))
                .collect(Collectors.toList());
        return ending.size() == 1 ? Optional.of(rule.toBuilder().path(ending.get(0)).build()) : Optional.empty();
    }

    private static String lastPart(final String path) {
        final String field = path.replace("[]", "");
        return field.substring(field.lastIndexOf('.') + 1);
    }
}
