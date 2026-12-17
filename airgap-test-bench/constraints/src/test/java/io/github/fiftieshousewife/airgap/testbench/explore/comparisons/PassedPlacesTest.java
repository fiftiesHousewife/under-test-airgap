package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PassedPlacesTest {

    private static final String DATE = "Accounts.validate:52";
    private static final String PRODUCT = "Accounts.validate:60";
    private static final String SAVED = "Accounts.save:80";

    @Test
    @DisplayName("A place an earlier try came out the same at and then got past is passed")
    void passesAPlaceAnEarlierTryGotPastWithTheSameOutcome() {
        assertThat(PassedPlaces.of(List.of(at(DATE, "false"), at(PRODUCT, "true")),
                List.of(List.of(at(DATE, "false"), at(PRODUCT, "false"), at(SAVED, "true")))))
                .containsExactly(DATE);
    }

    @Test
    @DisplayName("A place an earlier try came out otherwise at is not passed, though it got further")
    void keepsAPlaceAnEarlierTryCameOutOtherwiseAt() {
        assertThat(PassedPlaces.of(List.of(at(DATE, "true")),
                List.of(List.of(at(DATE, "false"), at(SAVED, "true"))))).isEmpty();
    }

    @Test
    @DisplayName("A place no earlier try went beyond, as code that checks every rule before it throws, is not passed")
    void keepsAPlaceNoEarlierTryWentBeyond() {
        assertThat(PassedPlaces.of(List.of(at(DATE, "false"), at(PRODUCT, "true")),
                List.of(List.of(at(DATE, "false"), at(PRODUCT, "false"))))).isEmpty();
    }

    @Test
    @DisplayName("A comparison the agent kept no place for is never passed")
    void passesNoComparisonWithoutAPlace() {
        assertThat(PassedPlaces.of(List.of(at(null, "false")), List.of(List.of(at(null, "false"), at(SAVED, "true")))))
                .isEmpty();
    }

    private static Comparison at(final String place, final String result) {
        return new Comparison("equals", null, List.of("a", "b"), Collections.emptyList(),
                new Outcome(place, null, result));
    }
}
