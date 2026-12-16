package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.NestedValues;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import io.github.fiftieshousewife.airgap.testbench.openapi.errors.FieldPaths;
import io.github.fiftieshousewife.airgap.testbench.openapi.errors.MapKeys;
import io.github.fiftieshousewife.airgap.testbench.openapi.errors.Rejections;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The requests one create sends: its operation's, with each value of a field the document doesn't give put in the
 * body by its path. Once a response shows the application reads a JSON object where the document gives a single
 * value (see Operation#opensAfter), the rest of its tries send an object.
 */
public final class CreateRequests {

    private static final int BAD_REQUEST = 400;
    private static final Pattern PASSED_WITH = Pattern.compile("(?:`(\\w+)` )?requires an? `(\\w+)` parameter");

    private Operation operation;

    /** @param operation the create's operation in the API document */
    public CreateRequests(final Operation operation) {
        this.operation = operation;
    }

    /**
     * @param body the try's values, by each field's path
     * @return the request that sends them
     * @throws IOException if the request's address can't be made
     */
    public Sent request(final Map<String, String> body) throws IOException {
        final Map<String, String> undocumented = new LinkedHashMap<>(body);
        undocumented.keySet().removeIf(name -> operation.fields().containsKey(name));
        final Sent request = operation.sent(body);
        return undocumented.isEmpty() ? request
                : request.toBuilder().body(NestedValues.with(request.getBody(), undocumented)).build();
    }

    // The fields a 400 holds the name of that the try didn't send, nor the first item of (see Rejections#toSend), each
    // the field the document gives that it ends, with that field's type, or as text; none for any other status
    Map<String, String> after(final int status, final String response, final Map<String, String> sent) {
        if (operation.opensAfter(status)) {
            operation = operation.withAnOpenJsonBody();
        }
        if (status != BAD_REQUEST) {
            return Collections.emptyMap();
        }
        final Map<String, String> missing = new LinkedHashMap<>();
        Rejections.toSend(operation, response, sent).stream().map(this::documented)
                .filter(name -> !sends(sent, name))
                .forEach(name -> missing.put(name, typeOf(name)));
        passedWith(response, sent).stream().filter(name -> !sends(sent, name))
                .forEach(name -> missing.putIfAbsent(name, typeOf(name)));
        MapKeys.toSend(response, sent).forEach(key -> missing.putIfAbsent(key, "string"));
        return missing;
    }

    // Whether the body sends the field, or the first item of a list by that name, as loans[0] is of loans
    private static boolean sends(final Map<String, String> sent, final String name) {
        return sent.containsKey(name) || sent.containsKey(name + "[0]");
    }

    // Each parameter a 400 says must be passed with a field, as "`transactionDate` requires a `dateFormat` parameter"
    // says, whether the error names it or the field: beside the field where the body sent it nested, as
    // charts.dateFormat is beside charts.fromDate, else the field the document gives
    private List<String> passedWith(final String response, final Map<String, String> sent) {
        final List<String> names = new ArrayList<>();
        final Matcher with = PASSED_WITH.matcher(response);
        while (with.find()) {
            final String parameter = with.group(2);
            names.add(nestedBeside(with.group(1), sent).map(parent -> parent + "." + parameter)
                    .orElseGet(() -> documented(parameter)));
        }
        return names;
    }

    // The object the body sent the field in, where it sent it nested and only there
    private static Optional<String> nestedBeside(final String field, final Map<String, String> sent) {
        if (field == null || sent.containsKey(field)) {
            return Optional.empty();
        }
        final List<String> paths = sent.keySet().stream()
                .filter(path -> path.endsWith("." + field))
                .collect(Collectors.toList());
        return paths.size() == 1
                ? Optional.of(paths.get(0).substring(0, paths.get(0).length() - field.length() - 1))
                : Optional.empty();
    }

    private String typeOf(final String name) {
        return operation.typeOf(name).isEmpty() ? "string" : operation.typeOf(name);
    }

    // The field the document gives that the path a 400 holds means (see FieldPaths); else the name as it is
    private String documented(final String name) {
        return FieldPaths.in(name, operation.fields().keySet()).orElse(name);
    }
}
