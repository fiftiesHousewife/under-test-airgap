package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.CallGraph;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The methods being walked, the outermost first. A call back into one of them is cut, and the method that calls back
 * is marked, so neither it nor any caller inside the one called back into is kept.
 */
public final class WalkingStack {

    private final List<Walking> stack = new ArrayList<>();

    /** @return the call graph the innermost method is walked by, or null when none is being walked */
    public CallGraph graph() {
        return stack.isEmpty() ? null : top().getGraph();
    }

    /** @return whether the key's method is being walked, the innermost then marked as calling back into it */
    public boolean callsBack(final String key) {
        final int caller = IntStream.range(0, stack.size())
                .filter(i -> stack.get(i).getKey().equals(key))
                .findFirst()
                .orElse(-1);
        if (caller >= 0) {
            top().callingBackTo(caller);
        }
        return caller >= 0;
    }

    public void push(final Walking walking) {
        stack.add(walking);
    }

    /** @return whether the innermost method called back into no method outside it, so its summary may be kept */
    public boolean isWhole(final Walking walking) {
        return walking.getCallsBackTo() >= stack.size() - 1;
    }

    /** Takes the innermost method off, its caller then calling back into what it called back into. */
    public void pop() {
        final Walking done = stack.remove(stack.size() - 1);
        if (!stack.isEmpty()) {
            top().callingBackTo(done.getCallsBackTo());
        }
    }

    private Walking top() {
        return stack.get(stack.size() - 1);
    }
}
