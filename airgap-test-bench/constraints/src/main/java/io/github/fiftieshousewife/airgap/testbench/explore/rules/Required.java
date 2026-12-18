package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import java.util.List;
import java.util.stream.Collectors;

// Each field a firm source requires, the schema's NOT NULL, the Java class's @NotNull or the code reading it, that the
// API document holds optional while it states other rules on the field: leaving the field out is what only the
// document takes. The document's side is shown as its required rule holding false
final class Required {

    private Required() {
    }

    static List<Conflict> unheld(final List<Rule> stated) {
        return stated.stream()
                .filter(rule -> rule.is(RuleKind.REQUIRED) && rule.getSource().firmness() == 0)
                .filter(rule -> documentsOptional(stated, rule.getFieldPath()))
                .map(rule -> Conflict.builder()
                        .path(rule.getFieldPath())
                        .keyword(RuleKind.REQUIRED.keyword())
                        .stricter(rule)
                        .looser(optional(stated, rule.getFieldPath()))
                        .build())
                .collect(Collectors.toList());
    }

    private static boolean documentsOptional(final List<Rule> stated, final FieldPath path) {
        return stated.stream().anyMatch(rule -> isDocuments(rule, path))
                && stated.stream().noneMatch(rule -> isDocuments(rule, path) && rule.is(RuleKind.REQUIRED));
    }

    private static Rule optional(final List<Rule> stated, final FieldPath path) {
        final Rule documented = stated.stream()
                .filter(rule -> isDocuments(rule, path))
                .findFirst()
                .orElseThrow(IllegalStateException::new);
        return documented.toBuilder()
                .kind(RuleKind.REQUIRED)
                .clearValues()
                .value("false")
                .build();
    }

    private static boolean isDocuments(final Rule rule, final FieldPath path) {
        return rule.getSource() == RuleSource.API_DOCUMENT && rule.getFieldPath().equals(path);
    }
}
