package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.RuleKind;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A create's model as it stands before its first request: for each field, the constraints its class declares, from
 * the bytecode, and those the API document gives it, ranked below them; and a date the document's examples show read
 * with a pattern and a locale other fields hold (see DocumentedDates).
 */
public final class StartingRules {

    private StartingRules() {
    }

    /**
     * @param operation the create's operation in the API document
     * @param declared the constraints the body's class declares, by each field's path (see BodyConstraints)
     * @param paths the paths of the fields the create sends
     * @return the model, holding a rule for each constraint
     */
    public static CreateRequestRules of(final Operation operation, final Map<String, Declared> declared,
            final Collection<String> paths) {
        final CreateRequestRules model = new CreateRequestRules();
        model.add(DocumentedDates.of(examples(operation, paths), about("", RuleSource.API_DOCUMENT, operation)));
        paths.forEach(path -> {
            model.add(ReadRules.declared(declared.getOrDefault(path, Declared.none()),
                    about(path, RuleSource.BYTECODE, operation)));
            model.add(ReadRules.declared(documented(operation, path), about(path, RuleSource.API_DOCUMENT, operation)));
        });
        return model;
    }

    // The example the document gives each field the create sends, by its path
    private static Map<String, String> examples(final Operation operation, final Collection<String> paths) {
        final Map<String, String> examples = new LinkedHashMap<>();
        operation.fields().forEach((name, example) -> {
            if (paths.contains(name)) {
                examples.put(name, example);
            }
        });
        return examples;
    }

    private static Declared documented(final Operation operation, final String path) {
        return new Declared(!operation.isOptional(path), operation.limitsOf(path), operation.allowedOf(path));
    }

    private static Rule about(final String path, final RuleSource evidence, final Operation operation) {
        return Rule.builder()
                .fieldPath(path)
                .kind(RuleKind.OTHER)
                .source(evidence)
                .readAt(operation.key())
                .build();
    }
}
