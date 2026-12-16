package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import java.util.Collection;
import java.util.Map;

/**
 * A create's model as it stands before its first request: for each field, the constraints its class declares, from
 * the bytecode, and those the API document gives it, ranked below them.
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
    public static CreateRules of(final Operation operation, final Map<String, Declared> declared,
            final Collection<String> paths) {
        final CreateRules model = new CreateRules();
        paths.forEach(path -> {
            model.add(ReadRules.declared(declared.getOrDefault(path, Declared.none()),
                    about(path, Evidence.BYTECODE, operation)));
            model.add(ReadRules.declared(documented(operation, path), about(path, Evidence.API_DOCUMENT, operation)));
        });
        return model;
    }

    private static Declared documented(final Operation operation, final String path) {
        return new Declared(!operation.isOptional(path), operation.limitsOf(path), operation.allowedOf(path));
    }

    private static Rule about(final String path, final Evidence evidence, final Operation operation) {
        return Rule.builder()
                .path(path)
                .keyword("")
                .evidence(evidence)
                .where(operation.key())
                .build();
    }
}
