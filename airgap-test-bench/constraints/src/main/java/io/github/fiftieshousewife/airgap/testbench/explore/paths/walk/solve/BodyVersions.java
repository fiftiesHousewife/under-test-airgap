package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.Json;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.EachKeys;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

// What is known of each of the last bodies held: its text, and each call's and condition's value on it, found by the
// body itself so a repair tried and dropped keeps what it found for when it is held again
final class BodyVersions {

    static final Object MISSING = new Object();
    private static final int KEPT = 4;
    private final Map<Object, Version> versions = new Recent();
    private final Solve s;

    BodyVersions(final Solve s) {
        this.s = s;
    }

    // The versions last used, the oldest dropped once more are kept
    @SuppressWarnings("serial")
    private static final class Recent extends LinkedHashMap<Object, Version> {
        private static final long serialVersionUID = 1L;

        Recent() {
            super(16, 0.75f, true);
        }

        @Override
        protected boolean removeEldestEntry(final Map.Entry<Object, Version> eldest) {
            return size() > KEPT;
        }
    }

    static final class Version {
        String text;
        final Map<Object, Object> calls = new HashMap<>();
        final Map<Object, Object> conds = new HashMap<>();
    }

    static final class Identity {
        final Object of;

        Identity(final Object of) {
            this.of = of;
        }

        @Override
        public boolean equals(final Object o) {
            return o instanceof Identity && ((Identity) o).of == of;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(of);
        }
    }

    Version version() {
        Version v = versions.get(new Identity(s.body));
        if (v == null) {
            v = new Version();
            versions.put(new Identity(s.body), v);
        }
        return v;
    }

    Object keyed(final Object e) {
        if (s.key == null || !EachKeys.readsKeys(e)) {
            return e;
        }
        return Arrays.asList(e, s.key);
    }

    // A value worked out on the body held, kept for it unless the solve ran out of time while working it out
    Object remembered(final Map<Object, Object> values, final Object at, final Object value) {
        if (System.nanoTime() <= s.deadline) {
            values.put(at, value);
        }
        return value;
    }

    String bodyText() {
        final Version v = version();
        if (v.text == null) {
            v.text = Json.write(s.body);
        }
        return v.text;
    }
}
