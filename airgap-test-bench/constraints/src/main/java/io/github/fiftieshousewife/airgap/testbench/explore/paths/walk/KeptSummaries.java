package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import java.util.HashMap;
import java.util.Map;

// The summaries walked, by their root and method, and by the method alone for code outside a walk that asks what path
// reading read, so that asking never walks a method again
final class KeptSummaries {

    private final Map<String, MethodSummary> byKey = new HashMap<>();
    private final Map<MethodRef, MethodSummary> byMethod = new HashMap<>();

    MethodSummary get(final String key) {
        return byKey.get(key);
    }

    MethodSummary of(final MethodRef method) {
        return byMethod.get(method);
    }

    void put(final String key, final MethodRef method, final MethodSummary s) {
        byKey.put(key, s);
        byMethod.putIfAbsent(method, s);
    }

    void clear() {
        byKey.clear();
        byMethod.clear();
    }
}
