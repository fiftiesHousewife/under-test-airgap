package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Slots;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.EachKeys;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

// What a path's verdict depends on in the body held, as one hash: the value and presence of each field its
// conditions read, the body's keys where they read each key, and the body's text where they read the body whole
final class BodyHashes {

    private static final long SEED = 1125899906842597L;
    final Map<PathTo, List<String>> readsOf = new IdentityHashMap<>();
    private final Map<PathTo, Boolean> onKeysOf = new IdentityHashMap<>();
    private final Map<PathTo, Boolean> raw = new IdentityHashMap<>();
    private final Map<String, Long> fieldHashes = new HashMap<>();
    private final Solve s;
    private Map<String, Object> hashedBody;

    BodyHashes(final Solve s) {
        this.s = s;
    }

    boolean onKeys(final PathTo p) {
        return onKeysOf.computeIfAbsent(p, q -> q.getConditions().stream().anyMatch(EachKeys::readsKeys));
    }

    long of(final PathTo p) {
        onBodyHeld();
        long values = SEED;
        for (final String f : readsOf.computeIfAbsent(p, PathFields::fieldsRead)) {
            values = 31 * values + fieldHash(f);
        }
        if (onKeys(p)) {
            values = 31 * values + s.body.keySet().hashCode();
        }
        if (raw.computeIfAbsent(p, this::readsWhole)) {
            values = 31 * values + s.versions.bodyText().hashCode();
        }
        return values;
    }

    private boolean readsWhole(final PathTo p) {
        return p.getConditions()
                .stream()
                .anyMatch(c -> Slots.slots(c.getLeft(), new HashSet<>(), 0).contains(s.bodyAt)
                        || c.getRight() != null && Slots.slots(c.getRight(), new HashSet<>(), 0).contains(s.bodyAt));
    }

    // A body is replaced, never changed, so its identity tells when what was worked out from it must be again
    private void onBodyHeld() {
        if (s.body != hashedBody) {
            hashedBody = s.body;
            fieldHashes.clear();
        }
    }

    // A field's name, value and presence in the body held, hashed once for each body
    private long fieldHash(final String f) {
        return fieldHashes.computeIfAbsent(f, this::hashOf);
    }

    private long hashOf(final String f) {
        final Object v = s.bodyEdits.lookup(f, false);
        final long value = v == null ? 0 : v instanceof Map || v instanceof List ? v.hashCode()
                : v.hashCode() * 7L + v.getClass().hashCode();
        return (31L * f.hashCode() + value) * 31 + (s.bodyEdits.lookup(f, true) != null ? 1 : 2);
    }
}
