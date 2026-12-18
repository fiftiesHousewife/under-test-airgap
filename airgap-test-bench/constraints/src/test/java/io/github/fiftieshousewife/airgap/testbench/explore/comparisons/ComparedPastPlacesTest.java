package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A comparison at a place an earlier try of the create got past gives a value only where it came out"
        + " otherwise there")
class ComparedPastPlacesTest {

    private static final String FUTURE = "Accounts.validate:52";

    @Test
    @DisplayName("A value past a date's ordering the try didn't pass keeps the side of each ordering it passed")
    void offersOnlyValuesPastTheOrderingNotPassedThatKeepTheSideOfEachPassedOne() {
        assertThat(ComparedPaths.byKeyword(new TriedComparisons(List.of(
                new Comparison("isAfter", "submittedOnDate", List.of("2011-03-01", "2026-12-17"),
                        Collections.emptyList(), new Outcome(FUTURE, null, "false")),
                new Comparison("isAfter", "submittedOnDate", List.of("2011-03-04", "2011-03-01"),
                        Collections.emptyList(), new Outcome("Accounts.validate:58", null, "true"))),
                new PassedPlaces(Set.of(FUTURE), Map.of()), new PlacedFields()),
                Map.of("submittedOnDate", "2011-03-01")))
                .isEqualTo(Map.of("submittedOnDate", Map.of("examples", List.of("2011-03-05"))));
    }

    @Test
    @DisplayName("A comparison at a place the try passed gives no value to try")
    void givesNothingForAComparisonAtAPlacePassed() {
        assertThat(ComparedPaths.byKeyword(new TriedComparisons(List.of(
                new Comparison("equals", null, List.of("LOAN", "SAVINGS"), Collections.emptyList(),
                        new Outcome(FUTURE, null, "false"))), new PassedPlaces(Set.of(FUTURE), Map.of()),
                new PlacedFields()),
                Map.of("type", "LOAN"))).isEmpty();
    }

    @Test
    @DisplayName("A comparison at a place an earlier try got past the other way gives the value it sent, not its own")
    void givesTheValueAnEarlierTryGotPastAPlaceWithWhereItCameOutOtherwise() {
        assertThat(ComparedPaths.byKeyword(new TriedComparisons(List.of(
                new Comparison("isAfter", "activationDate", List.of("2027-01-02", "2026-12-17"),
                        Collections.emptyList(), new Outcome(FUTURE, null, "true"))),
                new PassedPlaces(Set.of(), Map.of(FUTURE, List.of("2011-03-01"))), new PlacedFields()),
                Map.of("activationDate", "2027-01-02")))
                .isEqualTo(Map.of("activationDate", Map.of("examples", List.of("2011-03-01"))));
    }
}
