package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Held;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Kind;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Kinds;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Singular;
import lombok.Value;

/**
 * One rule a field's value must meet, in the API document's words: the field's whole path, such as
 * {@code order.allocationRule}; a keyword such as {@code enum}, {@code minimum}, {@code maxLength}, {@code pattern} or
 * {@code required}; the values it holds (the closed set, the bound, the pattern); where it was read from and where in
 * the application or the database; and, for a rule that holds only while another field is sent certain values, that
 * condition.
 */
@Value
@Builder(toBuilder = true)
public class Rule implements Held {

    String path;
    String keyword;
    @Singular
    List<String> values;
    Evidence evidence;
    String where;
    Condition when;

    @Override
    public int rank() {
        return evidence.rank();
    }

    /** @return what the rule's keyword means */
    public Kind kind() {
        return Kinds.of(keyword).kind();
    }

    /**
     * @param field a field's whole path
     * @param word a keyword
     * @return whether this rule is that field's, of that keyword
     */
    public boolean isOf(final String field, final String word) {
        return path.equals(field) && keyword.equals(word);
    }

    /**
     * @param of a kind of rule
     * @return whether this rule's keyword is that kind's
     */
    public boolean is(final Kinds of) {
        return of.keyword().equals(keyword);
    }

    /**
     * @param body the body being chosen, by each field's path
     * @return whether the rule holds for it: always, unless it holds only under a condition the body doesn't meet
     */
    public boolean holdsFor(final Map<String, String> body) {
        return when == null || when.isMetBy(body);
    }

    /** Builds a rule, its keyword given as a kind's (see {@link Kinds}) or, where read as text, as that text. */
    public static class RuleBuilder {

        /**
         * @param of the kind of rule
         * @return this builder, with the kind's keyword
         */
        public RuleBuilder kind(final Kinds of) {
            return keyword(of.keyword());
        }
    }
}
