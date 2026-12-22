package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.CallGraph;
import lombok.Getter;

/** A method being walked: its key, the root's call graph it is walked by, and the shallowest caller it calls into. */
@Getter
public final class Walking {

    private final String key;
    private final CallGraph graph;
    private int callsBackTo = Integer.MAX_VALUE;

    public Walking(final String key, final CallGraph graph) {
        this.key = key;
        this.graph = graph;
    }

    /** Keeps the shallower of the caller it calls back into and the one given. */
    public void callingBackTo(final int caller) {
        callsBackTo = Math.min(callsBackTo, caller);
    }
}
