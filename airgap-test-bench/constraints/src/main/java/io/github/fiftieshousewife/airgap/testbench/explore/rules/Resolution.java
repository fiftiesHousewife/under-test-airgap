package io.github.fiftieshousewife.airgap.testbench.explore.rules;

/**
 * How a conflict between two sources stands, settled by the body of the create's first success: open until then; met
 * by both where the value sent meets both rules, which leaves the value only the looser takes to a schema deficiency
 * test; the stricter held, or the looser held where the success sent a value the stricter refuses, which shows the
 * stricter source is wrong for this field.
 */
public enum Resolution {
    OPEN, MET_BY_BOTH, STRICTER_HELD, LOOSER_HELD
}
