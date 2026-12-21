package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;

@Getter
@SuppressWarnings("serial")
@SuppressFBWarnings(value = "EI_EXPOSE_REP2",
        justification = "A path is never changed once built, and the solve shares its conditions rather than copy"
                + " them")
public final class PathTo implements Serializable {
    private static final long serialVersionUID = 1L;
    private final List<Condition> conditions;
    private final Site site;

    public PathTo(final List<Condition> conditions, final Site site) {
        this.conditions = conditions;
        this.site = site;
    }
}
