package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// The markers a create's body holds, by field, and the fields whose markers a lookup showed are checked as unique
final class HeldMarkers {

    private final Map<String, String> held = new HashMap<>();
    private final Set<String> unique = new HashSet<>();

    void hold(final String field, final String marker) {
        held.put(field, marker);
    }

    void release(final String field) {
        held.remove(field);
    }

    // A field whose marker a lookup checked was unique: kept when the fields not shown to work are left out
    void keepUnique(final String field) {
        unique.add(field);
    }

    // The markers held, but for those kept as unique
    Map<String, String> doubted() {
        final Map<String, String> doubted = new HashMap<>(held);
        unique.forEach(doubted::remove);
        return doubted;
    }

    List<String> holding(final String value) {
        final List<String> holding = new ArrayList<>();
        held.forEach((field, marker) -> {
            if (marker.equals(value)) {
                holding.add(field);
            }
        });
        return holding;
    }

    // The fields whose markers aren't kept as unique, no longer held
    Set<String> releaseDoubted() {
        final Set<String> doubted = new HashSet<>(doubted().keySet());
        held.keySet().retainAll(unique);
        return doubted;
    }
}
