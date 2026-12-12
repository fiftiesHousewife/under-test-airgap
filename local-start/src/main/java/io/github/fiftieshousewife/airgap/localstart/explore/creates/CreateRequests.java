package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.Rejections;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// The requests one create sends: its operation's, with each value of a field the document doesn't give put in the
// body by its path. Once a response shows the application reads a JSON object where the document gives a single
// value (see Operation#opensAfter), the rest of its tries send an object
final class CreateRequests {

    private static final int BAD_REQUEST = 400;

    private Operation operation;

    CreateRequests(final Operation operation) {
        this.operation = operation;
    }

    Sent request(final Map<String, String> body) throws IOException {
        final Map<String, String> undocumented = new LinkedHashMap<>(body);
        undocumented.keySet().removeIf(name -> operation.fields().containsKey(name));
        final Sent request = operation.sent(body);
        return undocumented.isEmpty() ? request
                : request.toBuilder().body(NestedValues.with(request.getBody(), undocumented)).build();
    }

    // The fields a 400 holds the name of that the try didn't send (see Rejections#toSend), each the field the
    // document gives that it ends, with that field's type, or as text; none for any other status
    Map<String, String> after(final int status, final String response, final Map<String, String> sent) {
        if (operation.opensAfter(status)) {
            operation = operation.withAnOpenJsonBody();
        }
        if (status != BAD_REQUEST) {
            return Collections.emptyMap();
        }
        final Map<String, String> missing = new LinkedHashMap<>();
        Rejections.toSend(operation, response, sent).stream().map(this::documented)
                .filter(name -> !sent.containsKey(name))
                .forEach(name -> missing.put(name, typeOf(name)));
        return missing;
    }

    private String typeOf(final String name) {
        return operation.typeOf(name).isEmpty() ? "string" : operation.typeOf(name);
    }

    // The field the document gives whose name, or the last part of whose path, is the name a 400 holds, if only one
    // is; else the name as it is
    private String documented(final String name) {
        final List<String> ending = operation.fields().keySet().stream()
                .filter(field -> field.equals(name) || field.endsWith("." + name)).collect(Collectors.toList());
        return ending.size() == 1 ? ending.get(0) : name;
    }
}
