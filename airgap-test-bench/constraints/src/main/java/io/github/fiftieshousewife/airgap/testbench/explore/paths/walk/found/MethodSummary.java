package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.MethodGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Getter;

@Builder(toBuilder = true)
@Getter
public final class MethodSummary {
    public static final MethodSummary EMPTY = MethodSummary.builder()
            .paths(Collections.emptyList())
            .returned(new Unknown("opaque"))
            .returnsThis(false)
            .stores(Collections.emptyMap())
            .superArguments(Collections.emptyList())
            .superDescriptor(null)
            .deferred(Collections.emptyList())
            .graph(MethodGraph.EMPTY)
            .build();
    private final List<PathTo> paths;
    private final Term returned;
    private final boolean returnsThis;
    private final Map<String, Term> stores;
    private final List<Term> superArguments;
    private final String superDescriptor;
    private final List<DeferredCall> deferred;
    private final MethodGraph graph;

    /** @return the summary as a caller sees it through its call at the place given: each site reached through it */
    public MethodSummary through(final String call) {
        return paths.isEmpty() ? this : toBuilder()
                .paths(paths.stream()
                        .map(p -> new PathTo(p.getConditions(), p.getSite().through(call)))
                        .collect(Collectors.toList()))
                .build();
    }
}
