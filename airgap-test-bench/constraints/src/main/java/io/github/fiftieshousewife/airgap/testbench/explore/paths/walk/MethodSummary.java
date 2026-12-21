package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.Collections;
import java.util.List;
import java.util.Map;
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
            .build();
    private final List<PathTo> paths;
    private final Term returned;
    private final boolean returnsThis;
    private final Map<String, Term> stores;
    private final List<Term> superArguments;
    private final String superDescriptor;
    private final List<DeferredCall> deferred;

}
