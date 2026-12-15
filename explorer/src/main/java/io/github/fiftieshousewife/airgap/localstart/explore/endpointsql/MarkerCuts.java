package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

// Values cut to fit columns too short for them. A text marker is cut from its end, where markers differ, as every one
// starts the same; a cut that is a marker or another cut already moves a character towards the start, so two fields
// cut to the same size still send values of their own, and a marker cut to a size again is cut as it was before. A
// cut marker is a marker too. Any other value keeps its start
final class MarkerCuts {

    private final Set<String> issued;
    private final Map<List<Object>, String> cuts = new ConcurrentHashMap<>();

    MarkerCuts(final Set<String> issued) {
        this.issued = issued;
    }

    String of(final String value, final int most) {
        if (value.length() <= most) {
            return value;
        }
        return issued.contains(value) ? cuts.computeIfAbsent(Arrays.asList(value, most), ignored -> fresh(value, most))
                : value.substring(0, most);
    }

    private String fresh(final String marker, final int most) {
        final String cut = TextMarkers.hasTheForm(marker) && marker.indexOf('@') < 0 ? fromTheEnd(marker, most)
                : marker.substring(0, most);
        issued.add(cut);
        return cut;
    }

    private String fromTheEnd(final String marker, final int most) {
        return IntStream.rangeClosed(0, marker.length() - most)
                .mapToObj(back -> marker.substring(marker.length() - most - back, marker.length() - back))
                .filter(cut -> !issued.contains(cut)).findFirst().orElseGet(() -> marker.substring(0, most));
    }
}
