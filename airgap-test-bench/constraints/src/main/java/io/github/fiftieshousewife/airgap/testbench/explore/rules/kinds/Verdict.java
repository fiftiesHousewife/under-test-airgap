package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import java.util.Optional;

/** Whether a field's value meets a rule: it does, it breaks it, or the rule can't tell from the values sent. */
public enum Verdict {
    MEETS,
    BREAKS,
    UNKNOWN;

    /**
     * @param met whether the value meets the rule, if that can be told
     * @return the verdict it stands for
     */
    public static Verdict of(final Optional<Boolean> met) {
        return met.map(each -> each ? MEETS : BREAKS).orElse(UNKNOWN);
    }
}
