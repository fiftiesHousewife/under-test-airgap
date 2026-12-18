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
    RuleKind kind;
    @Singular
    List<String> values;
    RuleSource source;
    String readAt;
    Condition onlyWhen;

    @Override
    public int firmness() {
        return source.firmness();
    }

    /** @return the rule's keyword, as the API document's schema and the logs write it */
    public String getKeyword() {
        return kind.keyword();
    }

    // What the rule's kind does: how its rules combine and how a value is checked against one
    Kind behaviour() {
        return kind.kind();
    }

    /** @return whether this rule is of the kind given */
    public boolean is(final RuleKind of) {
        return kind == of;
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
                .filter(rule -> rule.behaviour().isLimit() && !rule.values.isEmpty())
                .forEach(rule -> limits.put(rule.kind.keyword(), rule.values.get(0)));
        return limits;
    }

    /** Builds a rule, its kind given as a {@link RuleKind} or, where read as text, as its keyword. */
    public static class RuleBuilder {

        /**
         * @param text a keyword as a source writes it, such as {@code maxLength}
         * @return this builder, with the kind that keyword names; one no kind has is {@link RuleKind#OTHER}
         */
        public RuleBuilder keyword(final String text) {
            return kind(RuleKind.of(text));
        }
    }
}
