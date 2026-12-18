package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PassedPlacesTest {

    private static final String DATE = "Accounts.validate:52";
    private static final String PRODUCT = "Accounts.validate:60";
    private static final String SAVED = "Accounts.save:80";

    @Test
    @DisplayName("A place an earlier try came out the same at and then got past is passed the same way")
    void passesAPlaceAnEarlierTryGotPastWithTheSameOutcome() {
        assertThat(PassedPlaces.of(List.of(at(DATE, "false", "a"), at(PRODUCT, "true", "a")),
                List.of(List.of(at(DATE, "false", "a"), at(PRODUCT, "false", "a"), at(SAVED, "true", "a")))))
                .isEqualTo(new PassedPlaces(Set.of(DATE), Map.of()));
    }

    @Test
    @DisplayName("A place an earlier try came out otherwise at and then got past holds the value that try sent there")
    void holdsTheValueAnEarlierTryGotPastWithWhereItCameOutOtherwise() {
        assertThat(PassedPlaces.of(List.of(at(DATE, "true", "2027-01-02")),
                List.of(List.of(at(DATE, "false", "2011-03-01"), at(SAVED, "true", "a")))))
                .isEqualTo(new PassedPlaces(Set.of(), Map.of(DATE, List.of("2011-03-01"))));
    }

    @Test
    @DisplayName("A place no earlier try went beyond, as code that checks every rule before it throws, is got past by"
            + " none")
    void keepsAPlaceNoEarlierTryWentBeyond() {
        assertThat(PassedPlaces.of(List.of(at(DATE, "false", "a"), at(PRODUCT, "true", "a")),
                List.of(List.of(at(DATE, "true", "b"), at(PRODUCT, "false", "b")))))
                .isEqualTo(PassedPlaces.NONE);
    }

    @Test
    @DisplayName("A comparison the agent kept no place for is got past by none")
    void passesNoComparisonWithoutAPlace() {
        assertThat(PassedPlaces.of(List.of(at(null, "false", "a")),
                List.of(List.of(at(null, "true", "b"), at(SAVED, "true", "b")))))
                .isEqualTo(PassedPlaces.NONE);
    }

    private static Comparison at(final String place, final String result, final String sent) {
        return new Comparison("equals", null, List.of(sent, "LIMIT"), Collections.emptyList(),
                new Outcome(place, null, result));
    }
}
