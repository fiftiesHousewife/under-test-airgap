package io.github.fiftieshousewife.airgap.testbench.explore.creates.values;

/**
 * How a value was fitted to its field's rules before it was sent: as proposed; cut or rewritten to meet a limit; one of
 * the field's allowed values in place of the one proposed; or sent though it breaks a rule, as no other value was known
 * to meet it.
 */
public enum Fit {
    AS_PROPOSED, RESHAPED, ALLOWED_VALUE, UNMET
}
