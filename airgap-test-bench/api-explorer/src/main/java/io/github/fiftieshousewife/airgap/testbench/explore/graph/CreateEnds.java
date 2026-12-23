package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// How a create sent through its graph ended: stopped with the last request's status and where it threw, else made
// in its own table, the first its request made a row in, as its own row is saved before the rows that hang off it, or
// else the first by name of the tables its code saves rows in; and the line logged for it
final class CreateEnds {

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

    static Map<String, Object> line(final String create, final GraphLoop.Ended ended) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("create", create);
        line.put("ended", ended.getSent().getStatus());
        line.put("body", ended.getBody());
        line.put("response", ended.getSent().getResponse());
        return line;
    }
}
