package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

/** What a path does for a body: fires when every condition holds, clear when one doesn't, else undecided. */
public enum Verdict {
    FIRES,
    CLEAR,
    UNDECIDED
}
