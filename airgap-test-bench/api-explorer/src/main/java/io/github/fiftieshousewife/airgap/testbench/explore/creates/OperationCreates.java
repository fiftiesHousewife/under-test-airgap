package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.reading.TryReading;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.states.MadeRows;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.states.RowAction;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.FirstBodies;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.FieldSource;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declarations;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.testbench.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.CreateRequestRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.RulesShown;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.ShownRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.StartingRules;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.SourcesLog;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import io.github.fiftieshousewife.airgap.testbench.types.JavaTypes;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import lombok.Builder;

// Each create of the API document as a create the work list runs, its body sent as CreateRequests sends it, with an
// id. Its fields and its starting model (see StartingRules) come from the document and the constraints the body's
// class declares, which rank above the document's, as the code is what the application checks
@Builder(toBuilder = true)
final class OperationCreates {

    private static final String NO_ROW = "an action's try looked up a row none meets";
    private final FirstBodies firsts;
    private final Function<Lookup, Optional<String>> rows;
    private final TryReading reading;
    private final CreatesRun.Sender sender;
    private final GrowingFile record;
    private final ServerFaults faults;
    private final DocumentExamples examples;
    @Builder.Default private final Predicate<TryOutcome> states = ignored -> false;
    private final Function<String, Map<String, String>> paths;
    private final Function<Fault, Map<String, String>> nullKeys;
    private final BiFunction<Fault, Set<String>, List<Rule>> codeValues;
    @Builder.Default private final Supplier<Set<String>> savedByLast = Collections::emptySet;
    @Builder.Default private final Function<Fault, Map<String, Declared>> codeChecks =
            ignored -> Collections.emptyMap();
    @Builder.Default private final MadeRows made = new MadeRows();
    @Builder.Default private final Declarations declared = ignored -> Collections.emptyMap();
    @Builder.Default private final SourcesLog sources = new SourcesLog(null);

    CreateRun of(final Operation operation) {
        final Map<String, Declared> code = declared.of(operation);
        final Map<String, Field> fields = fieldsOf(operation, code);
        final CreateRequestRules model = StartingRules.of(operation, code, fields.keySet());
        sources.fields(operation.key(), Field.described(fields, model));
        final CreateRequests requests = new CreateRequests(operation);
        final CreateTries tries = new CreateTries(fields, rows, firsts.of(operation.key(), fields.values(), model));
        return RequestedCreate.builder().route(operation.key()).tries(tries)
                .sender(body -> ruled(
                        operation.key(),
                        new ShownRules(model.version(), RulesShown.of(model, RequestValues.of(body))),
                        logged(operation.key(), tries.shown(body), sent(operation.key(), requests, body))))
                .reading(reading).states(states)
                .nullKeys(nullKeys).codeValues(codeValues).savedByLast(savedByLast).codeChecks(codeChecks)
                .examples(examples::of)
                .made(made).unreadMandatory(declared.unreadMandatory(operation)).build();
    }

    // Whether the action moved the row of the key: its body made by the tries as a create's is, the row's key and the
    // action's value fixed, with no state walk inside it, nor a row made with SQL for a lookup that found none
    boolean acted(final RowAction action, final String key) {
        final Map<String, String> fixed = action.values(key);
        return toBuilder().paths(ignored -> fixed).states(ignored -> false).made(new MadeRows()).build()
                .of(action.getOperation()).run(lookup -> rows.apply(lookup).map(GivenRow::made)
                        .orElseGet(() -> GivenRow.ended(Next.stopped(NO_ROW)))).getStep() == Next.Step.SUCCEEDED;
    }

    // Each field of its body, with the example the operation gives, else the one the document gives its name elsewhere
    Map<String, Field> fieldsOf(final Operation operation, final Map<String, Declared> code) {
        final Map<String, Field> fields = new LinkedHashMap<>();
        final Set<String> fixed = paths.apply(operation.key()).keySet();
        operation.fields().keySet().forEach(name -> {
            if (!operation.isInPath(name) && !fixed.contains(name)) {
                fields.put(name, field(operation, name, code.getOrDefault(name, Declared.none())));
            }
        });
        return fields;
    }

    // Typed by its class's format, else its Java type, else the document; a date's example in another pattern left out
    private Field field(final Operation operation, final String name, final Declared own) {
        final String format = own.getLimits().get("format");
        return Field.builder().name(name).type(own.getLimits().getOrDefault("format",
                        own.getLimits().getOrDefault("type", operation.typeOf(name))))
                .example(JavaTypes.isDated(format) ? null : exampleOf(operation, name))
                .allowed(operation.allowedOf(name))
                .limits(operation.limitsOf(name)).required(!operation.isOptional(name))
                .build();
    }

    private String exampleOf(final Operation operation, final String name) {
        final String given = operation.fields().get(name);
        return given == null || given.isEmpty() ? examples.of(name).orElse(null) : given;
    }

    private TrySent ruled(final String route, final ShownRules rules, final TrySent sent) {
        sources.ruled(route, sent.getRequestId(), rules);
        return sent;
    }

    private TrySent logged(final String route, final Map<String, FieldSource> fieldSources, final TrySent sent) {
        sources.tried(route, sent.getRequestId(), fieldSources);
        return sent;
    }

    // The try sent with an id, its response read with the exception its request met, if the agent kept one
    private TrySent sent(final String route, final CreateRequests requests, final Map<String, String> body) {
        try {
            final Map<String, String> sending = new LinkedHashMap<>(paths.apply(route));
            sending.putAll(body);
            final Sent request = requests.request(sending);
            final Map<String, String> headers = new LinkedHashMap<>(request.getHeaders());
            headers.put(ServerFaults.ID_HEADER, faults.nextId(sending));
            final TrySent sent = sender.send(route, sending, request.toBuilder().headers(headers).build());
            final Optional<Fault> thrown = sent.getStatus() / 100 == 2 ? Optional.empty() : faults.lastThrown();
            return sent.toBuilder().thrown(thrown.map(Fault::getText).orElse(null)).fault(thrown.orElse(null))
                    .missing(requests.after(sent.getStatus(), sent.getText(), body)).lines(record.gained()).build();
        } catch (IOException failed) {
            throw new UncheckedIOException(failed);
        }
    }
}
