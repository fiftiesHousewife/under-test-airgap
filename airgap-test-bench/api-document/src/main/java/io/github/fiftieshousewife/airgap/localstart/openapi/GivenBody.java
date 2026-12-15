package io.github.fiftieshousewife.airgap.localstart.openapi;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * A body the project's explore settings give an operation, sent as given: for a create whose body the explorer can't
 * grow from the application's responses, as one whose business rules fire on combinations of fields and name none.
 * The operation keeps only the values its address takes, so the explorer fills its path and query and sends the body
 * unchanged. It isn't the document's any more, so its 400s show no mismatch with the document.
 */
public final class GivenBody implements FilledBody {

    private final Map<?, ?> given;

    private GivenBody(final Map<?, ?> given) {
        this.given = given;
    }

    /**
     * @param operations the API document's operations
     * @param bodies the bodies the settings give, each by an operation's method and the end of its path as the
     *     document lists it, such as {@code POST /v1/loanproducts}
     * @return the operations, each one the settings give a body sending that body
     */
    public static List<Operation> applied(final List<Operation> operations, final Map<?, ?> bodies) {
        return operations.stream().map(operation -> bodyFor(operation, bodies)
                .map(body -> operation.toBuilder().body(new GivenBody(body)).properties(Collections.emptyList())
                        .form(false).described(false).build())
                .orElse(operation)).collect(Collectors.toList());
    }

    private static Optional<Map<?, ?>> bodyFor(final Operation operation, final Map<?, ?> bodies) {
        return bodies.entrySet().stream()
                .filter(entry -> entry.getValue() instanceof Map && isFor(operation, String.valueOf(entry.getKey())))
                .<Map<?, ?>>map(entry -> (Map<?, ?>) entry.getValue()).findFirst();
    }

    // Whether the key, a method and a path, names the operation: the same method, and a path its own ends with
    private static boolean isFor(final Operation operation, final String key) {
        final int space = key.indexOf(' ');
        return space > 0 && operation.getMethod().equals(key.substring(0, space))
                && operation.key().endsWith(key.substring(space + 1));
    }

    @Override
    public Map<?, ?> filled(final Map<String, String> values) {
        return Collections.unmodifiableMap(given);
    }
}
