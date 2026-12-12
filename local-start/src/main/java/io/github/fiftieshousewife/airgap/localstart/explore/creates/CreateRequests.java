package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.Rejections;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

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

    // The fields a 400 holds the name of that the try didn't send (see Rejections#toSend), each as text, as the
    // response holds no type; none for any other status
    Map<String, String> after(final int status, final String response, final Map<String, String> sent) {
        if (operation.opensAfter(status)) {
            operation = operation.withAnOpenJsonBody();
        }
        if (status != BAD_REQUEST) {
            return Collections.emptyMap();
        }
        final Map<String, String> missing = new LinkedHashMap<>();
        Rejections.toSend(operation, response, sent).forEach(name -> missing.put(name, "string"));
        return missing;
    }
}
