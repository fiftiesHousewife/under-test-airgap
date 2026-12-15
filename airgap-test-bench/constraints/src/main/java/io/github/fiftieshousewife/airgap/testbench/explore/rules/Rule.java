package io.github.fiftieshousewife.airgap.testbench.explore.rules;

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
public class Rule {

    String path;
    String keyword;
    @Singular
    List<String> values;
    Evidence evidence;
    String where;
    Condition when;

    /**
     * @param field a field's whole path
     * @param word a keyword
     * @return whether this rule is that field's, of that keyword
     */
    public boolean isOf(final String field, final String word) {
        return path.equals(field) && keyword.equals(word);
    }

    /**
     * @param body the body being chosen, by each field's path
     * @return whether the rule holds for it: always, unless it holds only under a condition the body doesn't meet
     */
    public boolean holdsFor(final Map<String, String> body) {
        return when == null || when.isMetBy(body);
    }
}
