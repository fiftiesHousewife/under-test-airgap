package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Evidence;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.ReadRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * What a try showed about a create's fields, added to its model (see {@link CreateRules}), and the values and limits
 * the model then holds for each field, for the next try: the code's values and comparisons, the checks its validators
 * make, and the values the database's CHECK clauses allow, each on the field sent the value the database rejected.
 */
public final class TriedRules {

    private final CreateRules model;
    private final String route;
    private final BiFunction<Fault, Set<String>, List<Rule>> codeValues;

    /**
     * @param model the create's model
     * @param route the create's route, where its rules were read
     * @param codeValues the rules the code shows after a try, from its comparisons and class files
     */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The create's own model, which it adds each try to")
    public TriedRules(final CreateRules model, final String route,
            final BiFunction<Fault, Set<String>, List<Rule>> codeValues) {
        this.model = model;
        this.route = route;
        this.codeValues = codeValues;
    }

    /**
     * @param read the try as TryReading read it, with the fields it lacked
     * @param checks what the validators at its exception's frames check, by the name the code reads each field by
     * @param tries the create's tries, with the body sent
     * @return the try read, with each field's values and limits from the model
     */
    public TryOutcome added(final TryOutcome read, final Map<String, Declared> checks, final CreateTries tries) {
        final Map<String, String> body = tries.body();
        model.add(codeValues.apply(read.getFault(), tries.paths()));
        model.add(ReadRules.checked(checks, body.keySet(), route));
        body.forEach((path, value) -> Optional.ofNullable(read.getCheckedValues().get(value))
                .ifPresent(declared -> model.add(ReadRules.declared(declared, Rule.builder()
                        .path(path)
                        .keyword("")
                        .evidence(Evidence.DATABASE_SCHEMA)
                        .where(route)
                        .build()))));
        return read.toBuilder()
                .codeChecks(model.limitsByPath(tries.paths(), body))
                .codeValues(model.candidatesByPath(tries.paths(), body))
                .checkedValues(Collections.emptyMap())
                .build();
    }
}
