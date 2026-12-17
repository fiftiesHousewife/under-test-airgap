package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PlacedFieldsTest {

    private static final String TERM = "Loans.validateTerm:31";
    private static final String POSITIVE = "Numbers.positive:12";

    @Test
    @DisplayName("A place tied to a field by a marker keeps the tie when the field is later sent a small number")
    void tiesAPlaceToItsFieldWhateverValueItHoldsLater() {
        final PlacedFields places = new PlacedFields();
        places.learn(List.of(at(TERM, "m-7310", "12")), Map.of("term", "m-7310", "period", "m-7311"));
        assertThat(ComparedPaths.byKeyword(tried(places, at(TERM, "2", "12")), Map.of("term", "2", "period", "2")))
                .isEqualTo(Map.of("term", Map.of("examples", List.of("12"))));
    }

    @Test
    @DisplayName("A place two fields reached, as a shared helper, ties neither by place: a small number ties no field")
    void tiesASharedPlaceToNoFieldByPlace() {
        final PlacedFields places = new PlacedFields();
        places.learn(List.of(at(POSITIVE, "m-7310", "0"), at(POSITIVE, "m-7311", "0")),
                Map.of("term", "m-7310", "period", "m-7311"));
        assertThat(ComparedPaths.byKeyword(tried(places, at(POSITIVE, "2", "0")), Map.of("term", "2", "period", "3")))
                .isEmpty();
    }

    private static TriedComparisons tried(final PlacedFields places, final Comparison comparison) {
        return new TriedComparisons(List.of(comparison), Collections.emptySet(), places);
    }

    private static Comparison at(final String place, final String value, final String other) {
        return new Comparison("equals", null, List.of(value, other), Collections.emptyList(),
                new Outcome(place, null, "false"));
    }
}
