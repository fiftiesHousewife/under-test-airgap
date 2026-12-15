package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.util.HashMap;
import java.util.Map;

// One thread's comparisons in the request it serves: at most 3 from each place, as a loop compares many times, and at
// most 500 in all, counted again from the next request
final class Compared {

    private static final int EACH_PLACE = 3;
    private static final int MOST = 500;
    private final Map<Integer, Integer> counts = new HashMap<>();
    private String request;
    private int total;

    boolean takes(final String id, final int place) {
        if (!id.equals(request)) {
            request = id;
            counts.clear();
            total = 0;
        }
        final int count = counts.getOrDefault(place, 0);
        if (count >= EACH_PLACE || total >= MOST) {
            return false;
        }
        counts.put(place, count + 1);
        total++;
        return true;
    }
}
