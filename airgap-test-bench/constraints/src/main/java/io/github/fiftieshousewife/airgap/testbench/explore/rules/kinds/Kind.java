package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import java.util.List;
import java.util.Optional;

/**
 * What one family of keywords means: whether a body meets a rule of it, and how the model treats it. Each default is
 * what a keyword with no meaning of its own gets.
 */
public interface Kind {

    /**
     * @param rule a rule of this kind
     * @param values the values of a request, the rule's field among them
     * @return whether the field's value in the body meets the rule, to settle a conflict; unknown where the kind
     *     can't say
     */
    default Verdict verdict(final Held rule, final RequestValues values) {
        return Verdict.UNKNOWN;
    }

    /**
     * @param rule a rule of this kind
     * @param values the values of a request, the rule's field among them
     * @return whether a value chosen for the field meets the rule; where the kind can't say, it does
     */
    default boolean isMetBy(final Held rule, final RequestValues values) {
        return verdict(rule, values) != Verdict.BREAKS;
    }

    /** @return whether the rule limits a field's value, as a bound or a type does, rather than offering values */
    default boolean isLimit() {
        return false;
    }

    /** @return whether rules of this kind from two sources are compared, and a conflict kept where they differ */
    default boolean isComparedAcrossSources() {
        return true;
    }

    /**
     * @param sameRank rules of equal rank for one field and keyword
     * @param <T> the rules' type
     * @return the rule that stands for them all and the values it holds, where the kind can combine them
     */
    default <T extends Held> Optional<Combination<T>> combination(final List<T> sameRank) {
        return Optional.empty();
    }

    /** @return whether a rule of the kind may be seen in parts, as one set's values seen a few at a time */
    default boolean isSeenInParts() {
        return false;
    }

    /** @param stating the rules each stating source holds @return whether one value can meet them all at once */
    default boolean canMeetAll(final List<? extends Held> stating) {
        return false;
    }

    /**
     * @param one a rule
     * @param other another for the same field and keyword
     * @param <T> the rules' type
     * @return which is the stricter, and a value only the looser takes, where the kind can order them
     */
    default <T extends Held> Optional<Order<T>> order(final T one, final T other) {
        return Optional.empty();
    }
}
