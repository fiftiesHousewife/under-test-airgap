package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import java.util.List;

final class ReferenceRules {

    private ReferenceRules() {
    }

    static Rule rule(final String keyword, final RuleSource evidence, final String... values) {
        return Rule.builder()
                .fieldPath("loan.reference")
                .keyword(keyword)
                .values(List.of(values))
                .source(evidence)
                .readAt(evidence.name())
                .build();
    }

    static CreateRequestRules model(final Rule... rules) {
        final CreateRequestRules model = new CreateRequestRules();
        model.add(List.of(rules));
        return model;
    }
}
