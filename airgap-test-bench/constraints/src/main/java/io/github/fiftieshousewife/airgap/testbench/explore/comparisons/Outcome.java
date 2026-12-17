package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import lombok.Value;

/**
 * Where a comparison was, as {@code class.method:line}; the relation a jump tests ({@code eq}, {@code ne}, {@code lt},
 * {@code ge}, {@code gt}, {@code le}, {@code null} or {@code nonnull}; null for a call); and its result: for a jump or
 * a call returning a boolean, {@code true} or {@code false}; for an ordering, its sign; for an enum's lookup by name,
 * {@code found}; {@code threw} for a call that ended in an exception. {@link #NONE} holds none of them, for a record
 * that kept none.
 */
@Value
public class Outcome {

    public static final Outcome NONE = new Outcome(null, null, null);

    String at;
    String relation;
    String result;
}
