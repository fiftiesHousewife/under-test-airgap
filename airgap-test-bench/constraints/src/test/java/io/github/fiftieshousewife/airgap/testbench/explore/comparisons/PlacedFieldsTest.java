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
    private static final String CODE = "Logins.validate:132";
    private static final String NOT_NULL = "Validator.notNull:195";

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

    @Test
    @DisplayName("A branch on a getter of a property the body lacks is no field's, at a place tied to a field")
    void tiesNoBranchOnAnotherPropertyByPlace() {
        final PlacedFields places = new PlacedFields();
        final Comparison code = new Comparison("equalsIgnoreCase", "getToken", List.of("3X6XS", "m-7310"),
                Collections.emptyList(), new Outcome(CODE, null, "false").withPlace(CODE + "#0"));
        final Comparison valid = new Comparison("branch", "isValid", List.of("true"), Collections.emptyList(),
                new Outcome(CODE, "eq", "false").withPlace(CODE + "#1"));
        places.learn(List.of(code, valid), Map.of("token", "m-7310"));
        assertThat(ComparedPaths.byKeyword(new TriedComparisons(List.of(code, valid), PassedPlaces.NONE, places),
                Map.of("token", "m-7310")))
                .isEqualTo(Map.of("token", Map.of("examples", List.of("3X6XS"))));
    }

    @Test
    @DisplayName("A branch on a flag the code passes along is no field's, at a line that checks a field")
    void tiesNoBranchOnTheCodesOwnFlagByPlace() {
        final PlacedFields places = new PlacedFields();
        final Comparison date = new Comparison("null", null, List.of("2026-12-25"), Collections.emptyList(),
                new Outcome(NOT_NULL, "nonnull", "true").withPlace(NOT_NULL + "#1"));
        final Comparison flag = new Comparison("branch", null, List.of("false"),
                Collections.emptyList(), new Outcome(NOT_NULL, "ne", "false").withPlace(NOT_NULL + "#0"));
        places.learn(List.of(date, flag), Map.of("date", "2026-12-25"));
        assertThat(ComparedPaths.byKeyword(new TriedComparisons(List.of(date, flag), PassedPlaces.NONE, places),
                Map.of("date", "2026-12-25")))
                .isEmpty();
    }

    private static TriedComparisons tried(final PlacedFields places, final Comparison comparison) {
        return new TriedComparisons(List.of(comparison), PassedPlaces.NONE, places);
    }

    private static Comparison at(final String place, final String value, final String other) {
        return new Comparison("equals", null, List.of(value, other), Collections.emptyList(),
                new Outcome(place, null, "false"));
    }
}
