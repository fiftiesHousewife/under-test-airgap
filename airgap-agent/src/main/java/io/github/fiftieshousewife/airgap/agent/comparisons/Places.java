package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.util.ArrayList;
import java.util.List;

// Every comparison the rewritten classes hold, by the number each probe passes, so a probe carries one number rather
// than its place's texts
final class Places {

    private static final List<Place> ALL = new ArrayList<>();

    private Places() {
    }

    static synchronized int add(final Place place) {
        ALL.add(place);
        return ALL.size() - 1;
    }

    static synchronized Place get(final int number) {
        return ALL.get(number);
    }
}
