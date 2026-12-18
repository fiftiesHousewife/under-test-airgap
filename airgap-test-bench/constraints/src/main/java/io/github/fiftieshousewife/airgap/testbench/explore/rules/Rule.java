package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Held;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Kind;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Singular;
import lombok.Value;

/**
 * One rule a field's value must meet, in the API document's words: the field's whole path ({@code fieldPath}), such as
 * {@code order.allocationRule}; a keyword such as {@code enum}, {@code minimum}, {@code maxLength}, {@code pattern} or
 * {@code required}; the values it holds (the closed set, the bound, the pattern); the source it was read from
 * ({@code source}) and the place in the application or the database ({@code readAt}); and, for a rule that applies
 * only while another field is sent certain values, that condition ({@code onlyWhen}).
 */
@Value
@Builder(toBuilder = true)
public class Rule implements Held {

    String fieldPath;
    String keyword;
    @Singular
    List<String> values;
    RuleSource source;
    String readAt;
    Condition onlyWhen;

    @Override
    public int firmness() {
        return source.firmness();
    }

    /** @return what the rule's keyword means */
    public Kind kind() {
        return RuleKind.of(keyword).kind();
    }

    /**
     * @param field a field's whole path
     * @param word a keyword
     * @return whether this rule is that field's, of that keyword
     */
    public boolean isOf(final String field, final String word) {
        return fieldPath.equals(field) && keyword.equals(word);
    }

    /** @return whether this rule is of the kind given */
    public boolean is(final RuleKind of) {
        return of.keyword().equals(keyword);
    }

    /**
     * @param body the body being chosen, by each field's path
     * @return whether the rule holds for it: always, unless it holds only under a condition the body doesn't meet
     */
    public boolean appliesTo(final Map<String, String> body) {
        return onlyWhen == null || onlyWhen.isMetBy(body);
    }

    /**
     * @param rules rules, such as a field's effective rules
     * @return the first value of each that limits a value, such as {@code maxLength} or {@code minimum}, by its keyword
     */
    public static Map<String, String> limitsOf(final Collection<Rule> rules) {
        final Map<String, String> limits = new LinkedHashMap<>();
        rules.stream()
                .filter(rule -> rule.kind().isLimit() && !rule.values.isEmpty())
                .forEach(rule -> limits.put(rule.keyword, rule.values.get(0)));
        return limits;
    }

    /** Builds a rule, its keyword given as a kind's (see {@link RuleKind}) or, where read as text, as that text. */
    public static class RuleBuilder {

        /** @return this builder, with the keyword of the kind given */
        public RuleBuilder kind(final RuleKind of) {
            return keyword(of.keyword());
        }
    }
}
