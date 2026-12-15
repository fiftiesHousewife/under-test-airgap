package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

// Two text markers that start with the same three characters, as many do, each cut to three: values of their own,
// each a marker, and the same again when cut again
class MarkerCutsTest {

    @Test
    void cutsTwoMarkersThatStartTheSameToValuesOfTheirOwn() {
        final List<String> pair = startingTheSame(new UniqueValueMarkers());

        final String first = UniqueValueMarkers.cut(pair.get(0), 3);
        final String second = UniqueValueMarkers.cut(pair.get(1), 3);

        assertAll(
                () -> assertThat(first).hasSize(3).isNotEqualTo(second),
                () -> assertThat(second).hasSize(3),
                () -> assertThat(UniqueValueMarkers.isMarker(first)).isTrue(),
                () -> assertThat(UniqueValueMarkers.cut(pair.get(0), 3)).isEqualTo(first));
    }

    @Test
    void cutsAValueNoRunMadeFromItsStart() {
        assertThat(UniqueValueMarkers.cut("Fixed deposit", 5)).isEqualTo("Fixed");
    }

    private static List<String> startingTheSame(final UniqueValueMarkers markers) {
        final Map<String, String> byStart = new HashMap<>();
        for (int field = 0;; field++) {
            final String marker = markers.forField("currency" + field, "string", "").get(0);
            final String other = byStart.putIfAbsent(marker.substring(0, 3), marker);
            if (other != null) {
                return List.of(other, marker);
            }
        }
    }
}
