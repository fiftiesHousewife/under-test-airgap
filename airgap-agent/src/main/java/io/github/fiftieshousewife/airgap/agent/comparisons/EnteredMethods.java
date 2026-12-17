package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

// One thread's methods entered for the request it serves, by each method's number, in the order first entered, at
// most 5,000; a request of another id starts the set again
final class EnteredMethods {

    private static final int MOST = 5000;
    private final Set<Integer> numbers = new LinkedHashSet<>();
    private String id;

    void add(final String request, final int number) {
        if (!request.equals(id)) {
            id = request;
            numbers.clear();
        }
        if (numbers.size() < MOST) {
            numbers.add(number);
        }
    }

    // The methods the request entered, given once, as it ends
    List<Integer> takeFor(final String request) {
        if (!request.equals(id)) {
            return Collections.emptyList();
        }
        final List<Integer> taken = new ArrayList<>(numbers);
        numbers.clear();
        id = null;
        return taken;
    }
}
