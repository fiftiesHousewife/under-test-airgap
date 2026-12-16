package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.NotTaken;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Evidence;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.ReadRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

/**
 * What a try showed about a create's fields, added to its model (see {@link CreateRules}), and the values and limits
 * the model then holds for each field, for the next try: the code's values and comparisons, the checks its validators
 * make, what the schema holds on each column an INSERT wrote (the values a CHECK allows, the most characters a text
 * column takes), on the one field that sent the value bound there, and what a failure's message shows (see
 * MessageRules), at a message's rank; the table a field's value refers to and a later day it was sent (see
 * SentValueRules); the plain value of each type a message showed, from the firmest source. A value more than one
 * field sent, such as a 1, is tied to none of them.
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
     * @param names fields a try lacked, each as the source that showed it holds it required
     * @param evidence that source
     * @return these rules, each field's {@code required} rule added to the model
     */
    public TriedRules requiredBy(final Collection<String> names, final Evidence evidence) {
        names.forEach(name -> model.add(Collections.singletonList(about(name, evidence).toBuilder()
                .keyword("required")
                .build())));
        return this;
    }

    /** @param fields each field a failure said the application doesn't take, a {@code not} rule at a message's rank */
    public void notTaken(final Collection<NotTaken> fields) {
        fields.forEach(field -> model.add(Collections.singletonList(about(field.getField(), Evidence.MESSAGE)
                .toBuilder()
                .keyword("not")
                .values(field.getValue() == null ? Collections.emptySet() : Collections.singleton(field.getValue()))
                .build())));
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
        addSchema(read, body);
        final List<Rule> messages = MessageRules.of(read, body, route);
        model.add(messages);
        model.add(SentValueRules.of(read, tries, route));
        return read.toBuilder()
                .typed(typed(messages, body))
                .codeChecks(model.limitsByPath(tries.paths(), body))
                .codeValues(model.candidatesByPath(tries.paths(), body))
                .clearRequired()
                .required(required(read, tries.paths(), body))
                .clearNotTaken()
                .notTaken(notTaken(body))
                .clearColumnConstraints()
                .build();
    }

    // What the schema holds on the column each value was written to, on the one field that sent it
    private void addSchema(final TryOutcome read, final Map<String, String> body) {
        final Map<String, Declared> columns = new LinkedHashMap<>();
        read.getColumnConstraints().forEach(each -> columns.put(each.getKey(), each.getValue()));
        body.forEach((path, value) -> Optional.ofNullable(columns.get(value))
                .filter(ignored -> Collections.frequency(body.values(), value) == 1)
                .ifPresent(declared -> model.add(ReadRules.declared(declared, about(path, Evidence.DATABASE_SCHEMA)))));
    }

    // The fields the model holds required, of those the create sends and those the try lacked; none the application
    // said it doesn't take
    private Set<String> required(final TryOutcome read, final Set<String> paths, final Map<String, String> body) {
        final Set<String> all = new LinkedHashSet<>(paths);
        all.addAll(read.getMissing().keySet());
        return all.stream()
                .filter(path -> model.decided(path, "required", body).isPresent())
                .filter(path -> !model.decided(path, "not", body).isPresent())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // The plain value of the type the model holds for each field this try's message typed, from the firmest source;
    // the message's own where that source's type has none, as text, the JSON a reader of a number still takes, does
    private Map<String, String> typed(final List<Rule> messages, final Map<String, String> body) {
        final Map<String, String> typed = new LinkedHashMap<>();
        messages.stream()
                .filter(TypeRules::isAboutType)
                .forEach(rule -> {
                    final Optional<String> firmest = model.decided(rule.getPath(), rule.getKeyword(), body)
                            .flatMap(TypeRules::plainOf);
                    (firmest.isPresent() ? firmest : TypeRules.plainOf(rule))
                            .ifPresent(plain -> typed.putIfAbsent(rule.getPath(), plain));
                });
        return typed;
    }

    // The fields sent that the model holds the application doesn't take
    private Set<String> notTaken(final Map<String, String> body) {
        return body.keySet().stream()
                .filter(path -> model.decided(path, "not", body).isPresent())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Rule about(final String path, final Evidence evidence) {
        return Rule.builder()
                .path(path)
                .keyword("")
                .evidence(evidence)
                .where(route)
                .build();
    }
}
