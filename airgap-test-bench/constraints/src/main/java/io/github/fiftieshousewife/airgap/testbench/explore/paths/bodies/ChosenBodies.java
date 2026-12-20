package io.github.fiftieshousewife.airgap.testbench.explore.paths.bodies;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.HandlerMethod;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.calls.Summaries;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.choose.Choice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.choose.Chooser;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.classes.Hierarchy;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.ChainRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.MethodRuns;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.objectweb.asm.tree.analysis.AnalyzerException;

/**
 * The body each create's first request sends, chosen from the ways to each error site its handler reaches, before the
 * first request. The application's classes are those under the handler's top two packages, such as {@code org/example},
 * read once for each.
 */
public final class ChosenBodies {

    private final ClassPathFiles files;
    private final ClassFiles classes;
    private final MethodRuns runs;
    private final Map<String, Summaries> byPackage = new HashMap<>();

    /**
     * @param files the application's class path
     * @param runs runs a call only the application's code decides
     */
    public ChosenBodies(final ClassPathFiles files, final MethodRuns runs) {
        this.files = files;
        this.classes = new ClassFiles(files);
        this.runs = runs;
    }

    /**
     * @param handler the method the route runs, as the routes file holds it, {@code a.b.C.name}
     * @param example the API document's example body, the body choosing starts from
     * @param rows the rows the chain made before this request
     * @return the body chosen and the log of each edit, if the handler is in the application's classes
     * @throws AnalyzerException if a method the handler calls can't be read
     */
    public Optional<Choice> of(final String handler, final Object example, final ChainRows rows)
            throws AnalyzerException {
        final Optional<List<PathTo>> paths = pathsOf(handler);
        return paths.isPresent() ? Optional.of(new Chooser(paths.get(), rows, runs).choose(example))
                : Optional.empty();
    }

    /**
     * @param handler the method the route runs, as the routes file holds it, {@code a.b.C.name}
     * @return each way to an error site the handler reaches, if the handler is in the application's classes
     * @throws AnalyzerException if a method the handler calls can't be read
     */
    public Optional<List<PathTo>> pathsOf(final String handler) throws AnalyzerException {
        final Optional<HandlerMethod> method = HandlerMethod.of(classes, handler);
        if (!method.isPresent()) {
            return Optional.empty();
        }
        return Optional.of(summariesFor(method.get().getOwner())
                .of(method.get().getOwner(), method.get().getName(), method.get().getDescriptor())
                .getPaths());
    }

    /** @return each limit the analysis reached, for every handler read so far, where rules may then be missed */
    public Set<String> limitsReached() {
        final Set<String> limits = new TreeSet<>();
        byPackage.values().forEach(summaries -> limits.addAll(summaries.getLimitsReached()));
        return limits;
    }

    private Summaries summariesFor(final String owner) {
        return byPackage.computeIfAbsent(TopPackages.of(owner), top -> new Summaries(classes, Hierarchy.of(classes,
                files.classesUnder(top).stream()
                        .map(path -> path.substring(0, path.length() - ".class".length()))
                        .collect(Collectors.toList()))));
    }
}
