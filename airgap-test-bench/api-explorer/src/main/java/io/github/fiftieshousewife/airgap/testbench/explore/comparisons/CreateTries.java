package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// One create's tries so far: the comparisons each request met, by its id, and the field each place compares
final class CreateTries {

    private final Map<String, List<Comparison>> byId = new LinkedHashMap<>();
    private final PlacedFields places = new PlacedFields();

    // The try's comparisons, with the places an earlier try got past and the fields the tries so far tie places to
    TriedComparisons tried(final String id, final List<Comparison> now, final Map<String, String> body) {
        byId.remove(id);
        places.learn(now, body);
        final TriedComparisons tried = new TriedComparisons(now, PassedPlaces.of(now, new ArrayList<>(byId.values())),
                places);
        byId.put(id, now);
        return tried;
    }
}
