package io.github.fiftieshousewife.airgap.localstart.explore.creates.allowed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import io.github.fiftieshousewife.airgap.localstart.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

// The values offered each field whose value a validator's checks don't take: one of the code's closed set, whatever
// the field's type, a number brought within its range though the document types it as text, a marker cut to the most
// characters; none for a value that meets them or a field no check is on
class CheckedOffersTest {

    private static Map<String, String> pairs(final String... keysAndValues) {
        final Map<String, String> pairs = new LinkedHashMap<>();
        for (int at = 0; at < keysAndValues.length; at += 2) {
            pairs.put(keysAndValues[at], keysAndValues[at + 1]);
        }
        return pairs;
    }

    @Test
    void offersAValueTheChecksTakeForEachFieldWhoseValueTheyDont() {
        final Map<String, Declared> checks = new LinkedHashMap<>();
        checks.put("frequency", new Declared(false, Collections.emptyMap(), List.of("0", "1", "2")));
        checks.put("termInMonths", new Declared(false, pairs("minimum", "1", "maximum", "36"), List.of()));
        checks.put("currency", new Declared(false, pairs("maxLength", "3"), List.of()));
        checks.put("graceDays", new Declared(false, pairs("minimum", "1"), List.of()));

        assertThat(CheckedOffers.of(pairs("frequency", "integer", "loan.termInMonths", "string", "currency", "string"),
                pairs("frequency", "7", "loan.termInMonths", "6037", "currency", "agpsa6", "graceDays", "4",
                        "note", "agqbt2"), checks)).containsOnly(
                entry("frequency", Set.of("0", "1", "2")), entry("loan.termInMonths", Set.of("1")),
                entry("currency", new LinkedHashSet<>(List.of(UniqueValueMarkers.cut("agpsa6", 3)))));
    }
}
