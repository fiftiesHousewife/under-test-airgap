package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// One thread's methods entered for the request it serves, by each method's number, in the order last entered: the
// 5,000 entered most recently, as the methods that throw are entered late; a request of another id starts again
final class EnteredMethods {

    private static final int MOST = 5000;
    private final Map<Integer, Boolean> numbers = new LinkedHashMap<>(16, 0.75f, true);
    private String id;

    void add(final String request, final int number) {
        if (!request.equals(id)) {
            id = request;
            numbers.clear();
        }
        numbers.put(number, Boolean.TRUE);
        if (numbers.size() > MOST) {
            numbers.remove(numbers.keySet().iterator().next());
        }
    }

    // The methods the request entered, given once, as it ends
    List<Integer> takeFor(final String request) {
        if (!request.equals(id)) {
            return Collections.emptyList();
        }
        final List<Integer> taken = new ArrayList<>(numbers.keySet());
        numbers.clear();
        id = null;
        return taken;
    }
}
