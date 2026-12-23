package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.Judging.State;
// The verdict of a path's conditions evaluated in turn: clear at the first that is false, may fire where one is
// unknown before any throws, and fires otherwise
final class Tally {

    boolean unknown;
    private boolean throwing;

    Tally(final boolean unknown) {
        this.unknown = unknown;
    }

    // Whether the conditions may still all hold once this value is added
    boolean add(final Object v) {
        if (Boolean.FALSE.equals(v)) {
            return false;
        }
        unknown |= v == Solve.UNKNOWN;
        throwing |= v == Solve.THROWS && !unknown;
        return true;
    }

    State state() {
        return unknown && !throwing ? State.MAYBE : State.FIRES;
    }
}
