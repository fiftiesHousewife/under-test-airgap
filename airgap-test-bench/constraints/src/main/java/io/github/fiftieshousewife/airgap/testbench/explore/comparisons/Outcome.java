package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Value;
import lombok.With;

/**
 * Where a comparison was, as {@code class.method:line}; the relation a jump tests ({@code eq}, {@code ne}, {@code lt},
 * {@code ge}, {@code gt}, {@code le}, {@code null} or {@code nonnull}; null for a call); and its result: for a jump or
 * a call returning a boolean, {@code true} or {@code false}; for an ordering, its sign; for an enum's lookup by name,
 * {@code found}; {@code threw} for a call that ended in an exception; and the comparison's place, its line and which
 * comparison of its method it is, as {@code class.method:line#2}, as one line can hold several: the line alone where
 * the record holds no more; and the call that led to its method, as {@code class.method(descriptor)#call}, which call
 * of its method it is, null where none of the application's code made it. {@link #NONE} holds none of them, for a
 * record that kept none.
 */
@Value
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Outcome {

    public static final Outcome NONE = new Outcome(null, null, null);

    String at;
    String relation;
    String result;
    @With String place;
    @With
    @EqualsAndHashCode.Exclude
    String site;

    /**
     * @param at where the comparison was
     * @param relation the relation a jump tests
     * @param result how it came out
     */
    public Outcome(final String at, final String relation, final String result) {
        this(at, relation, result, at, null);
    }
}
