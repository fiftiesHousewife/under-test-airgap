package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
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
// no body sent twice, until a request gets further (see GraphSent); then on from that one, until a 2xx or the most
// requests allowed. Where no edit gets further, it goes back to the request before and tries the edits left there.
// An edit that got no further from one body is tried last from the others, as it most often fails there too.
// Each request is logged as it is sent: its id, the edit that made its body, the body, its status, where it threw and
// how many comparisons the agent kept for it
@Builder
final class GraphLoop {

    private final Sender sending;
    private final Edits near;
    private final Consumer<Map<String, Object>> log;
    @Builder.Default
    private final int most = 200;
    private final Set<String> sentBodies = new HashSet<>();
    private final List<GraphSent> requests = new ArrayList<>();
    private final Set<String> failed = new HashSet<>();

    // Where the requests ended: the 2xx, or the furthest request, the one most edits on from the first
    Ended run(final Map<String, Object> start) throws IOException {
        final GraphWay way = new GraphWay(new Ended(start, sent(start, "first")));
        while (way.isGoing(requests.size() < most)) {
            way.went(passed(way.at()));
        }
        return way.ended();
    }

    // The first edit whose request got further than the body's did
    private Optional<Ended> passed(final Ended at) throws IOException {
        if (at.getSent().getFault() == null) {
            return Optional.empty();
        }
        final List<Map.Entry<String, Map<String, Object>>> edits = new ArrayList<>(near.of(at.getBody(), at.getSent()));
        edits.sort(Comparator.comparing(e -> failed.contains(e.getKey())));
        for (final Map.Entry<String, Map<String, Object>> edit : edits) {
            final Optional<Ended> on = tried(edit, at.getSent());
            if (on.isPresent()) {
                return on;
            }
        }
        return Optional.empty();
    }

    // The edit's request, if its body was never sent before, there is a request left, and it got further than the
    // earlier one
    private Optional<Ended> tried(final Map.Entry<String, Map<String, Object>> edit, final GraphSent earlier)
            throws IOException {
        if (requests.size() >= most || !sentBodies.add(JsonWriting.of(edit.getValue()))) {
            return Optional.empty();
        }
        final GraphSent next = sent(edit.getValue(), edit.getKey());
        if (!next.isFurtherThan(earlier)) {
            failed.add(edit.getKey());
            return Optional.empty();
        }
        return Optional.of(new Ended(edit.getValue(), next));
    }

    private GraphSent sent(final Map<String, Object> body, final String edit) throws IOException {
        sentBodies.add(JsonWriting.of(body));
        final GraphSent request = sending.send(body);
        requests.add(request);
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("id", request.getId());
        line.put("edit", edit);
        line.put("body", body);
        line.put("status", request.getStatus());
        line.put("thrown", request.thrownAt());
        line.put("exception", request.getFault() == null ? "" : request.getFault().getException());
        line.put("compared", request.getCompared());
        log.accept(line);
        return request;
    }

    // Sends a body, and reads what the agent recorded of its request
    interface Sender {
        GraphSent send(Map<String, Object> body) throws IOException;
    }

    // The edits a body's gates nearest a throw offer, by what each changes
    interface Edits {
        List<Map.Entry<String, Map<String, Object>>> of(Map<String, Object> body, GraphSent sent);
    }

    // Where the requests stand: the body last sent that moved them on, and its request
    @Value
    static class Ended {
        Map<String, Object> body;
        GraphSent sent;
    }
}
