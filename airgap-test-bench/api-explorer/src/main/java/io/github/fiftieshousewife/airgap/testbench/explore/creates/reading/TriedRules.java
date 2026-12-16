package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.ExpectedValues;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Evidence;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.ReadRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.testbench.explore.types.TypedMessages;
import io.github.fiftieshousewife.airgap.testbench.openapi.errors.OfferedValues;
import io.github.fiftieshousewife.airgap.testbench.openapi.errors.Rejections;
import java.util.Collection;
import java.util.Collections;
import java.util.stream.Collectors;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * What a try showed about a create's fields, added to its model (see {@link CreateRules}), and the values and limits
 * the model then holds for each field, for the next try: the code's values and comparisons, the checks its validators
 * make, what the schema holds on each column an INSERT wrote (the values a CHECK allows, the most characters a text
 * column takes), on the one field that sent the value bound there, and the closed sets a failure's message lists, at
 * a message's rank, with the value a rule expected and the most characters a message says a field takes. A value
 * more than one field sent, such as a 1, is tied to none of them.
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
        addMessage(read, body);
        return read.toBuilder()
                .codeChecks(model.limitsByPath(tries.paths(), body))
                .codeValues(model.candidatesByPath(tries.paths(), body))
                .clearRequired()
                .required(required(read, tries.paths(), body))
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

    // What a failure's message shows of a field: a closed set it lists; the value a rule that names no field expected
    // (see ExpectedValues), as a set of one; and the most characters it says the field takes (see Rejections)
    private void addMessage(final TryOutcome read, final Map<String, String> body) {
        listedByMessage(read, body).forEach((path, values) -> add(path, "enum", values));
        ExpectedValues.of(read.getText(), body)
                .forEach((path, value) -> add(path, "enum", Collections.singleton(value)));
        Rejections.mostCharacters(read.getText(), body)
                .forEach((path, most) -> add(path, "maxLength", Collections.singleton(String.valueOf(most))));
    }

    private void add(final String path, final String keyword, final Collection<String> values) {
        model.add(Collections.singletonList(about(path, Evidence.MESSAGE).toBuilder()
                .keyword(keyword)
                .values(values)
                .build()));
    }

    // The closed sets a failure's message lists for a field it names, as "must be one of [A, B]" does, or a message
    // naming the type a field takes does (see OfferedValues and TypedMessages)
    private static Map<String, Set<String>> listedByMessage(final TryOutcome read, final Map<String, String> body) {
        final Map<String, Set<String>> listed = new LinkedHashMap<>(OfferedValues.of(read.getText(), body));
        TypedMessages.listed(Objects.toString(read.getText(), "") + "\n" + Objects.toString(read.getThrown(), ""),
                body).forEach(listed::putIfAbsent);
        return listed;
    }

    // The fields the model holds required, of those the create sends and those the try lacked
    private Set<String> required(final TryOutcome read, final Set<String> paths, final Map<String, String> body) {
        final Set<String> all = new LinkedHashSet<>(paths);
        all.addAll(read.getMissing().keySet());
        return all.stream()
                .filter(path -> model.decided(path, "required", body).isPresent())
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
