package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// The strongly connected components of a call graph, each node's numbered, by Kosaraju's two passes: the order each
// node is finished in, then each component found from the last finished over the calls reversed. A method that calls
// itself, or calls one that calls it back, shares a number with it; a method in no cycle has one of its own. Both
// passes keep their own stacks, so a deep graph doesn't overflow the thread's
final class Components {

    private Components() {
    }

    static Map<MethodRef, Integer> of(final Map<MethodRef, List<MethodRef>> calls) {
        final List<MethodRef> finished = finishOrder(calls);
        final Map<MethodRef, List<MethodRef>> callers = reversed(calls);
        final Map<MethodRef, Integer> out = new LinkedHashMap<>();
        for (int i = finished.size() - 1; i >= 0; i--) {
            if (!out.containsKey(finished.get(i))) {
                mark(finished.get(i), callers, out);
            }
        }
        return out;
    }

    private static List<MethodRef> finishOrder(final Map<MethodRef, List<MethodRef>> calls) {
        final FirstPass pass = new FirstPass(calls);
        calls.keySet().forEach(pass::from);
        return pass.finished;
    }

    private static Map<MethodRef, List<MethodRef>> reversed(final Map<MethodRef, List<MethodRef>> calls) {
        final Map<MethodRef, List<MethodRef>> out = new LinkedHashMap<>();
        calls.forEach((from, to) -> to.forEach(t -> out.computeIfAbsent(t, ignoredK -> new ArrayList<>()).add(from)));
        return out;
    }

    private static void mark(final MethodRef root, final Map<MethodRef, List<MethodRef>> callers,
            final Map<MethodRef, Integer> out) {
        final int number = out.size();
        final Deque<MethodRef> next = new ArrayDeque<>(Collections.singleton(root));
        out.put(root, number);
        while (!next.isEmpty()) {
            callers.getOrDefault(next.pop(), Collections.emptyList())
                    .stream()
                    .filter(c -> out.putIfAbsent(c, number) == null)
                    .forEach(next::push);
        }
    }

    // The first pass: depth first from each start, each node added once every node it calls is finished
    private static final class FirstPass {
        final Map<MethodRef, List<MethodRef>> calls;
        final Set<MethodRef> seen = new HashSet<>();
        final List<MethodRef> finished = new ArrayList<>();

        FirstPass(final Map<MethodRef, List<MethodRef>> calls) {
            this.calls = calls;
        }

        void from(final MethodRef start) {
            final Deque<Visit> stack = new ArrayDeque<>();
            if (seen.add(start)) {
                stack.push(new Visit(start));
            }
            while (!stack.isEmpty()) {
                final MethodRef next = stack.peek().next(calls);
                if (next == null) {
                    finished.add(stack.pop().node);
                } else if (seen.add(next)) {
                    stack.push(new Visit(next));
                }
            }
        }
    }

    // A node on the first pass's stack, with how many of its calls are followed so far
    private static final class Visit {
        final MethodRef node;
        int followed;

        Visit(final MethodRef node) {
            this.node = node;
        }

        MethodRef next(final Map<MethodRef, List<MethodRef>> calls) {
            final List<MethodRef> each = calls.getOrDefault(node, Collections.emptyList());
            return followed < each.size() ? each.get(followed++) : null;
        }
    }
}
