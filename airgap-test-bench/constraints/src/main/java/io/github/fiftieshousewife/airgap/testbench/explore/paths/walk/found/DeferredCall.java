package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.io.Serializable;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Builder
@Getter
@SuppressWarnings("serial")
public final class DeferredCall implements Serializable {
    private static final long serialVersionUID = 1L;
    private final Term target;
    private final String descriptor;
    private final List<Term> arguments;
    private final List<Condition> conditions;

}
