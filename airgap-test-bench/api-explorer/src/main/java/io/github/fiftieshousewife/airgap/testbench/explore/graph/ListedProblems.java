package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

// How many problems a response lists: the most items of the lists nearest the top of its JSON, as a response listing
// each error the code collected has one for each, and a list deeper in it, such as an error's arguments, may be a value
// the body sent; none where it isn't JSON or holds no list
final class ListedProblems {

    private static final int DEEPEST = 8;

    private ListedProblems() {
    }

    static int in(final String response) {
        try {
            return nearestTop(JsonText.parse(response));
        } catch (final IllegalArgumentException | ClassCastException e) {
            return 0;
        }
    }

    private static int nearestTop(final Object json) {
        List<Object> level = new ArrayList<>();
        level.add(json);
        for (int depth = 0; depth <= DEEPEST && !level.isEmpty(); depth++) {
            final int most = level.stream()
                    .filter(List.class::isInstance)
                    .mapToInt(v -> ((List<?>) v).size())
                    .max()
                    .orElse(-1);
            if (most >= 0) {
                return most;
            }
            level = below(level);
        }
        return 0;
    }

    private static List<Object> below(final List<Object> level) {
        final List<Object> next = new ArrayList<>();
        level.stream()
                .filter(Map.class::isInstance)
                .map(v -> (Collection<?>) ((Map<?, ?>) v).values())
                .forEach(next::addAll);
        return next;
    }
}
