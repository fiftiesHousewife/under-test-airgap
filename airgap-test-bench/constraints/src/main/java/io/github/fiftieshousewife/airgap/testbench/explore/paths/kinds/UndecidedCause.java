package io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds;

/**
 * Why a path is undecided for a body: the first condition that can't be decided holds a merge of branches whose
 * conditions were lost, a value past the size bound, a loop, an instruction the analysis doesn't read, a row the chain
 * didn't make, a call that couldn't be run, or a loop over the body's keys; else one the causes above don't cover.
 */
public enum UndecidedCause {
    MERGE_WITHOUT_CONDITIONS,
    SIZE_BOUND,
    LOOP,
    NOT_READ,
    ROW_NOT_MADE,
    CALL_NOT_RUN,
    KEYS,
    OTHER
}
