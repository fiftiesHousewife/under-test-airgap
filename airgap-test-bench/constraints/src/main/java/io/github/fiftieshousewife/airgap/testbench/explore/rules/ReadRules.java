package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.ComparedPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.Comparison;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** What each source reads about a create's fields, as rules for its {@link CreateRules}. */
public final class ReadRules {

    private ReadRules() {
    }

    /**
     * @param comparisons the comparisons a try's request met
     * @param body the try's body, by each field's path
     * @param where where the comparisons were read, such as the request's id
     * @return for each field the comparisons were of, a closed set of the values the code compared it with
     */
    public static List<Rule> compared(final List<Comparison> comparisons, final Map<String, String> body,
            final String where) {
        final List<Rule> rules = new ArrayList<>();
        ComparedPaths.of(comparisons, body).forEach((path, values) -> rules.add(Rule.builder().path(path)
                .keyword("enum").values(values).evidence(Evidence.COMPARISON).where(where).build()));
        return rules;
    }

    /**
     * @param declared what the constraints on one field hold
     * @param about the field's path, the evidence and where it was read, as a rule with no keyword yet
     * @return a rule for each: {@code required}, each limit by its keyword, and {@code enum} for a closed set
     */
    public static List<Rule> declared(final Declared declared, final Rule about) {
        final List<Rule> rules = new ArrayList<>();
        if (declared.isRequired()) {
            rules.add(about.toBuilder().keyword("required").clearValues().build());
        }
        declared.getLimits().forEach((keyword, value) -> rules.add(about.toBuilder().keyword(keyword).clearValues()
                .values(Collections.singletonList(value)).build()));
        if (!declared.getAllowed().isEmpty()) {
            rules.add(about.toBuilder().keyword("enum").clearValues().values(declared.getAllowed()).build());
        }
        return rules;
    }
}
