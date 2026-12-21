package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.util.HashMap;
import java.util.Map;

/**
 * The summaries walked, by their root and method, and by the method alone for code outside a walk that asks what path
 * reading read, so that asking never walks a method again.
 */
public final class KeptSummaries {

    private final Map<String, MethodSummary> byKey = new HashMap<>();
    private final Map<MethodRef, MethodSummary> byMethod = new HashMap<>();

    /** @return the summary kept by the root and method's key, or null */
    public MethodSummary get(final String key) {
        return byKey.get(key);
    }

    /** @return the summary first kept for the method, whatever its root, or null */
    public MethodSummary of(final MethodRef method) {
        return byMethod.get(method);
    }

    /** Keeps the summary by the root and method's key, and by the method where none was kept for it yet. */
    public void put(final String key, final MethodRef method, final MethodSummary s) {
        byKey.put(key, s);
        byMethod.putIfAbsent(method, s);
    }

    /** Lets go of every summary kept. */
    public void clear() {
        byKey.clear();
        byMethod.clear();
    }
}
