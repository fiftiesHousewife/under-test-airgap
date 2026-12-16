package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import java.util.List;

final class ReferenceRules {

    private ReferenceRules() {
    }

    static Rule rule(final String keyword, final Evidence evidence, final String... values) {
        return Rule.builder()
                .path("loan.reference")
                .keyword(keyword)
                .values(List.of(values))
                .evidence(evidence)
                .where(evidence.name())
                .build();
    }

    static CreateRules model(final Rule... rules) {
        final CreateRules model = new CreateRules();
        model.add(List.of(rules));
        return model;
    }
}
