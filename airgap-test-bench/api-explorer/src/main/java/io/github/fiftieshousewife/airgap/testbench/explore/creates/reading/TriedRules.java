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
import io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds.Kinds;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.util.Arrays;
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
 * MessageRules, ItemFields), at a message's rank; the table a field's value refers to and a later day it was sent (see
 * SentValueRules); the plain value of each type a message showed, from the firmest source; and each row the code looks
 * a field up in that the try didn't reach, or two ids sent must be related by (see ReferencedRows). A success settles
 * the model's conflicts. A value more than one field sent, such as a 1, is tied to none of them.
 */
public final class TriedRules {

    private static final List<String> BOOLEANS = Arrays.asList("true", "false");
    private final CreateRules model;
    private final String route;
    private final BiFunction<Fault, Set<String>, List<Rule>> codeValues;

    /**
     * @param model the create's model
     * @param route the create's route, where its rules were read
     * @param codeValues the rules the code shows after a try, from its comparisons and class files */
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
                .kind(Kinds.REQUIRED)
                .build())));
        return this;
    }

    /** @param fields each field a failure said the application doesn't take, held at a message's rank */
    public void notTaken(final Collection<NotTaken> fields) {
        fields.forEach(field -> model.add(Collections.singletonList(about(field.getField(), Evidence.MESSAGE)
                .toBuilder()
                .keyword(CreateRules.NOT_TAKEN)
                .values(field.getValue() == null ? Collections.emptySet() : Collections.singleton(field.getValue()))
                .build())));
    }

    /**
     * @param read the try as TryReading read it, with the fields it lacked; the code's rules read only if it failed
     * @param checks what the validators at its exception's frames check, by the name the code reads each field by
     * @param tries the create's tries, with the body sent
     * @return the try read, with each field's values and limits from the model
     */
    public TryOutcome added(final TryOutcome read, final Map<String, Declared> checks, final CreateTries tries) {
        final Map<String, String> body = tries.body();
        model.add(read.getStatus() / 100 == 2 ? Collections.emptyList()
                : codeValues.apply(read.getFault(), tries.paths()));
        model.add(ReadRules.checked(checks, withLacked(tries.paths(), read), route));
        addSchema(read, body);
        final List<Rule> messages = MessageRules.of(read, body, route);
        model.add(messages);
        model.add(ItemFields.of(read.getText(), tries.paths(), route));
        addSent(read, tries, body);
        return read.toBuilder()
                .typed(TypeRules.typed(messages, model, body))
                .clearRequired()
                .required(required(read, tries.paths(), body))
                .clearNotTaken()
                .notTaken(LeftOut.of(model, body))
                .lookups(ReferencedRows.of(model, read, tries))
                .clearColumnConstraints()
                .build();
    }

    // What the values sent showed, and, after a success, how each conflict between sources was settled
    private void addSent(final TryOutcome read, final CreateTries tries, final Map<String, String> body) {
        model.add(SentValueRules.of(read, tries, route));
        if (read.getStatus() / 100 == 2) {
            model.settle(body);
        }
    }

    // What the schema holds on the column each value was written to, on the one field that sent it; not true or false,
    // which a request writes to many columns
    private void addSchema(final TryOutcome read, final Map<String, String> body) {
        final Map<String, Declared> columns = new LinkedHashMap<>();
        read.getColumnConstraints().forEach(each -> columns.put(each.getKey(), each.getValue()));
        body.forEach((path, value) -> Optional.ofNullable(columns.get(value))
                .filter(ignored -> Collections.frequency(body.values(), value) == 1 && !BOOLEANS.contains(value))
                .ifPresent(declared -> model.add(ReadRules.declared(declared, about(path, Evidence.DATABASE_SCHEMA)))));
    }

    // The fields the model holds required, of those the create sends and those the try lacked, none it doesn't take;
    // and one needed while another not required is left out, so a body cut down keeps one of the two
    private Set<String> required(final TryOutcome read, final Set<String> paths, final Map<String, String> body) {
        final Set<String> required = requiredIn(read, paths, body);
        final Map<String, String> cut = new LinkedHashMap<>(body);
        cut.keySet().retainAll(required);
        required.addAll(requiredIn(read, paths, cut));
        return required;
    }

    private Set<String> requiredIn(final TryOutcome read, final Set<String> paths, final Map<String, String> body) {
        return withLacked(paths, read).stream()
                .filter(path -> model.decided(path, "required", body).isPresent())
                .filter(path -> !model.decided(path, CreateRules.NOT_TAKEN, body).isPresent())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static Set<String> withLacked(final Collection<String> paths, final TryOutcome read) {
        final Set<String> all = new LinkedHashSet<>(paths);
        all.addAll(read.getMissing().keySet());
        return all;
    }

    private Rule about(final String path, final Evidence evidence) {
        return Rule.builder().path(path).kind(Kinds.OTHER).evidence(evidence).where(route).build();
    }
}
