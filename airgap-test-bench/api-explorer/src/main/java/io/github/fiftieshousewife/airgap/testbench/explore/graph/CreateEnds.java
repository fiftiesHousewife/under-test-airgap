package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.NotTaken;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

// How a create sent through its graph ended: stopped with the last request's status and where it threw, else made
// in its own table, the first its request made a row in, as its own row is saved before the rows that hang off it, or
// else the first by name of the tables its code saves rows in; and the line logged for it
final class CreateEnds {

    private static final String NOT_TAKEN = "the code doesn't take it: sent with any value, it leaves no route to the"
            + " handler's return";

    private CreateEnds() {
    }

    static CreateThrough.Made of(final GraphLoop.Ended ended, final Map<String, String> keys, final Set<String> saved) {
        final GraphSent last = ended.getSent();
        if (!last.isSuccess()) {
            return new CreateThrough.Made(Next.stopped(String.format(Locale.ROOT, "%d at %s", last.getStatus(),
                    last.thrownAt())), Collections.emptyMap());
        }
        final String own = keys.isEmpty() ? saved.stream().sorted().findFirst().orElse("")
                : keys.keySet().iterator().next();
        return new CreateThrough.Made(Next.made(own), keys);
    }

    // The create that succeeded, with each field of the document's own example that its request left out and that
    // the code doesn't take: sent with any value, the field leaves the handler no route to its return
    static CreateThrough.Made withNotTaken(final CreateThrough.Made made, final Map<String, Object> example,
            final Predicate<String> notTaken) {
        if (!made.getEnd().isMade()) {
            return made;
        }
        final List<NotTaken> fields = example.entrySet()
                .stream()
                .filter(field -> notTaken.test(field.getKey()))
                .map(field -> new NotTaken(field.getKey(), asText(field.getValue()), NOT_TAKEN))
                .collect(Collectors.toList());
        return fields.isEmpty() ? made : new CreateThrough.Made(made.getEnd().withNotTaken(fields), made.getKeys());
    }

    private static String asText(final Object value) {
        return value instanceof Map || value instanceof List ? JsonWriting.of(value) : String.valueOf(value);
    }

    static Map<String, Object> line(final String create, final GraphLoop.Ended ended) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("create", create);
        line.put("ended", ended.getSent().getStatus());
        line.put("body", ended.getBody());
        line.put("response", ended.getSent().getResponse());
        return line;
    }
}
