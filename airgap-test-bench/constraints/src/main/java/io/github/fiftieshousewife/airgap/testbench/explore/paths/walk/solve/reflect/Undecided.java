package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect;

// A call whose answer the solve can't give: the judging leaves the condition undecided
public final class Undecided extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public Undecided(final String what) {
        super(what, null, false, false);
    }
}
