package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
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

    FieldPath fieldPath;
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
     * @param values the values being chosen for a request
     * @return whether the rule holds for them: always, unless it holds only under a condition they don't meet
     */
    public boolean appliesTo(final RequestValues values) {
        return onlyWhen == null || onlyWhen.isMetBy(values);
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

    /**
     * Builds a rule, its kind given as a {@link RuleKind} or, where read as text, as its keyword, and its field as a
     * {@link FieldPath} or as the path's text. Its field path is declared here, as the two ways to set it would
     * otherwise stop Lombok making it, and Lombok's {@code build} reads it.
     */
    public static class RuleBuilder {

        @SuppressWarnings({"PMD.UnusedPrivateField", "PMD.AvoidFieldNameMatchingMethodName"})
        private FieldPath fieldPath;

        /**
         * @param path the field's whole path
         * @return this builder, for that field
         */
        public RuleBuilder fieldPath(final FieldPath path) {
            this.fieldPath = path;
            return this;
        }

        /**
         * @param text the field's whole path, as a request's values are keyed by it
         * @return this builder, for that field
         */
        public RuleBuilder fieldPath(final String text) {
            return fieldPath(FieldPath.of(text));
        }

        /**
         * @param text a keyword as a source writes it, such as {@code maxLength}
         * @return this builder, with the kind that keyword names; one no kind has is {@link RuleKind#OTHER}
         */
        public RuleBuilder keyword(final String text) {
            return kind(RuleKind.of(text));
        }
    }
}
