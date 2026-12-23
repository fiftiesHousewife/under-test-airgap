package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

// The requests that each got further than the one before, the newest first, and the furthest any reached
final class GraphWay {

    private final Deque<GraphLoop.Ended> steps = new ArrayDeque<>();
    private GraphLoop.Ended furthest;
    private int deepest = 1;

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
        if (steps.size() > deepest) {
            deepest = steps.size();
            furthest = on.get();
        }
    }

    GraphLoop.Ended ended() {
        return !steps.isEmpty() && steps.peek().getSent().isSuccess() ? steps.peek() : furthest;
    }
}
