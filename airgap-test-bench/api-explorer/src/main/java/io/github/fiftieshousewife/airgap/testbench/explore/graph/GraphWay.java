package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

// The requests each gone on from, the newest first, and the furthest any reached: the latest that got further than
// the furthest before it, so a request gone on from with no progress, sideways or round a throw, is not it
final class GraphWay {

    private final Deque<GraphLoop.Ended> steps = new ArrayDeque<>();
    private GraphLoop.Ended furthest;

    GraphWay(final GraphLoop.Ended first) {
        steps.push(first);
        furthest = first;
    }

    boolean isGoing(final boolean requestsLeft) {
        return requestsLeft && !steps.isEmpty() && !steps.peek().getSent().isSuccess();
    }

    GraphLoop.Ended at() {
        return steps.peek();
    }

    // On to the request given, or back to the one before where none got further
    void went(final Optional<GraphLoop.Ended> on) {
        if (!on.isPresent()) {
            steps.pop();
            return;
        }
        steps.push(on.get());
        if (on.get().getSent().isFurtherThan(furthest.getSent())) {
            furthest = on.get();
        }
    }

    GraphLoop.Ended ended() {
        return !steps.isEmpty() && steps.peek().getSent().isSuccess() ? steps.peek() : furthest;
    }
}
