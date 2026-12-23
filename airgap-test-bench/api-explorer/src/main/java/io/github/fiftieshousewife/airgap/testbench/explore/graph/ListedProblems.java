package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// How many problems a response lists: the most items of the lists nearest the top of its JSON, as a response listing
// each error the code collected has one for each, and a list deeper in it, such as an error's arguments, may be a value
// the body sent; none where it isn't JSON or holds no list
final class ListedProblems {

    private static final int DEEPEST = 8;

    private ListedProblems() {
    }

    static int in(final String response) {
        return listed(response).size();
    }

    // The problems themselves: the items of the longest of those lists
    static List<?> listed(final String response) {
        try {
            return nearestTop(JsonText.parse(response));
        } catch (final IllegalArgumentException | ClassCastException e) {
            return Collections.emptyList();
        }
    }

    private static List<?> nearestTop(final Object json) {
        List<Object> level = new ArrayList<>();
        level.add(json);
        for (int depth = 0; depth <= DEEPEST && !level.isEmpty(); depth++) {
            final Optional<List<?>> longest = level.stream()
                    .filter(List.class::isInstance)
                    .<List<?>>map(v -> (List<?>) v)
                    .max(Comparator.comparingInt(List::size));
            if (longest.isPresent()) {
                return longest.get();
            }
            level = below(level);
        }
        return Collections.emptyList();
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
