package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import lombok.Builder;

// Each create of the API document as a create the work list runs: its fields from the document, each try's body sent
// as the operation sends it, with an id, and the lines the SQL record gained while it ran and the exception the request
// met read with the try's response
@Builder
final class OperationCreates {

    private final FirstBodies firsts;
    private final Function<Lookup, Optional<String>> rows;
    private final TryReading reading;
    private final CreatesRun.Sender sender;
    private final GrowingFile record;
    private final ServerFaults faults;
    private final DocumentExamples examples;
    private final Predicate<TryOutcome> states;
    private final Function<Fault, Map<String, String>> nullKeys;

    CreateRun of(final Operation operation) {
        final Map<String, Field> fields = fieldsOf(operation);
        return RequestedCreate.builder().route(operation.key())
                .tries(new CreateTries(fields, rows, firsts.of(operation.key(), fields.values())))
                .sender(body -> sent(operation, body)).reading(reading).states(states).nullKeys(nullKeys).build();
    }

    // Each field of its body, with the example the operation gives, else the one the document gives its name elsewhere
    private Map<String, Field> fieldsOf(final Operation operation) {
        final Map<String, Field> fields = new LinkedHashMap<>();
        operation.fields().forEach((name, given) -> {
            if (!operation.isInPath(name)) {
                fields.put(name, Field.builder().name(name).type(operation.typeOf(name))
                        .example(given == null || given.isEmpty() ? examples.of(name).orElse(null) : given)
                        .allowed(operation.allowedOf(name)).required(!operation.isOptional(name)).build());
            }
        });
        return fields;
    }

    // The request, with each value of a field the document doesn't give put in its body by its path
    private static Sent withUndocumented(final Operation operation, final Map<String, String> body) throws IOException {
        final Map<String, String> undocumented = new LinkedHashMap<>(body);
        undocumented.keySet().removeIf(name -> operation.fields().containsKey(name));
        final Sent request = operation.sent(body);
        return undocumented.isEmpty() ? request
                : request.toBuilder().body(NestedValues.with(request.getBody(), undocumented)).build();
    }

    // The try sent with an id, its response read with the exception its request met, if the agent kept one
    private TrySent sent(final Operation operation, final Map<String, String> body) {
        try {
            final Sent request = withUndocumented(operation, body);
            final Map<String, String> headers = new LinkedHashMap<>(request.getHeaders());
            headers.put(ServerFaults.ID_HEADER, faults.nextId());
            final TrySent sent = sender.send(request.toBuilder().headers(headers).build());
            final Optional<Fault> thrown = sent.getStatus() / 100 == 2 ? Optional.empty() : faults.lastThrown();
            return sent.toBuilder().thrown(thrown.map(Fault::getText).orElse(null)).fault(thrown.orElse(null))
                    .lines(record.gained()).build();
        } catch (IOException failed) {
            throw new UncheckedIOException(failed);
        }
    }
}
