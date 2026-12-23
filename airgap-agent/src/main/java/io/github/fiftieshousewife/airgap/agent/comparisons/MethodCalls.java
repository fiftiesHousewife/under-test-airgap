package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.util.ArrayList;
import java.util.List;

// A rewritten method's name, as class.method, its descriptor, and the line of each call it makes, in the order its
// code holds them, 0 where its class holds no lines
final class MethodCalls {

    private final String name;
    private final String descriptor;
    private final List<Integer> lines = new ArrayList<>();

    MethodCalls(final String name, final String descriptor) {
        this.name = name;
        this.descriptor = descriptor;
    }

    String getName() {
        return name;
    }

    String getDescriptor() {
        return descriptor;
    }

    List<Integer> getLines() {
        return lines;
    }

    // The next call's place among the method's calls
    int called(final int line) {
        lines.add(line);
        return lines.size() - 1;
    }
}
