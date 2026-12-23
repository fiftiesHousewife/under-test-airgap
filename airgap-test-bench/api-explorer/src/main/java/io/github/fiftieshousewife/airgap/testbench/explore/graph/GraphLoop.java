package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import lombok.Builder;
import lombok.Value;

// The requests of one create: the body sent; on a failure, the edits the gates nearest its throw offer, one a request,
// each edit at a throw tried once, until a request passes the throw; then on from where that one failed, until a 2xx,
// an edit no request passes the throw with, or the most requests allowed. Each request is logged as it is sent: its id,
// the edit that made its body, the body, its status and where it threw
@Builder
final class GraphLoop {

    private final Sender sending;
    private final Edits near;
    private final Consumer<Map<String, Object>> log;
    @Builder.Default
    private final int most = 40;
    private final Set<String> triedAt = new HashSet<>();
    private final List<GraphSent> requests = new ArrayList<>();

    Ended run(final Map<String, Object> start) throws IOException {
        Ended at = new Ended(start, sent(start, "first"));
        while (!at.getSent().isSuccess() && requests.size() < most) {
            final Optional<Ended> on = passed(at);
            if (!on.isPresent()) {
                break;
            }
            at = on.get();
        }
        return at;
    }

    // The first edit whose request ends otherwise than at the throw the body's did
    private Optional<Ended> passed(final Ended at) throws IOException {
        final Fault fault = at.getSent().getFault();
        if (fault == null) {
            return Optional.empty();
        }
        for (final Map.Entry<String, Map<String, Object>> edit : near.of(at.getBody(), fault)) {
            final Optional<Ended> on = tried(edit, fault.getAt());
            if (on.isPresent()) {
                return on;
            }
        }
        return Optional.empty();
    }

    // The edit's request, if it is the edit's first at the throw, there is a request left, and it passes the throw: a
    // 2xx, or a throw the agent kept elsewhere
    private Optional<Ended> tried(final Map.Entry<String, Map<String, Object>> edit, final String thrown)
            throws IOException {
        if (requests.size() >= most || !triedAt.add(thrown + " " + edit.getKey())) {
            return Optional.empty();
        }
        final GraphSent next = sent(edit.getValue(), edit.getKey());
        return next.passes(thrown) ? Optional.of(new Ended(edit.getValue(), next)) : Optional.empty();
    }

    private GraphSent sent(final Map<String, Object> body, final String edit) throws IOException {
        final GraphSent request = sending.send(body);
        requests.add(request);
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("id", request.getId());
        line.put("edit", edit);
        line.put("body", body);
        line.put("status", request.getStatus());
        line.put("thrown", request.thrownAt());
        line.put("exception", request.getFault() == null ? "" : request.getFault().getException());
        log.accept(line);
        return request;
    }

    // Sends a body, and reads what the agent recorded of its request
    interface Sender {
        GraphSent send(Map<String, Object> body) throws IOException;
    }

    // The edits a body's gates nearest a throw offer, by what each changes
    interface Edits {
        List<Map.Entry<String, Map<String, Object>>> of(Map<String, Object> body, Fault fault);
    }

    // Where the requests stand: the body last sent that moved them on, and its request
    @Value
    static class Ended {
        Map<String, Object> body;
        GraphSent sent;
    }
}
