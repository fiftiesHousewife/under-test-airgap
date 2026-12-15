package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import org.junit.jupiter.api.Test;

class CandidatesTest {

    @Test
    void holdsAWholeNumberAsTheIntegerTypeOfTheField() {
        assertAll(
                () -> assertThat(Candidates.as(300, Integer.class)).contains(300),
                () -> assertThat(Candidates.as(300.0, int.class)).contains(300),
                () -> assertThat(Candidates.as(300, Long.class)).contains(300L),
                () -> assertThat(Candidates.as(300, long.class)).contains(300L),
                () -> assertThat(Candidates.as(3, Short.class)).contains((short) 3),
                () -> assertThat(Candidates.as(3L, short.class)).contains((short) 3));
    }

    @Test
    void holdsNoFractionInAnIntegerField() {
        assertThat(Candidates.as(1.5, Integer.class)).isEmpty();
    }

    @Test
    void holdsNoNumberThatIsNotFinite() {
        assertThat(Candidates.as(Double.NaN, Integer.class)).isEmpty();
    }

    @Test
    void holdsTextOnlyInATextField() {
        assertAll(
                () -> assertThat(Candidates.as("ACTIVE", String.class)).contains("ACTIVE"),
                () -> assertThat(Candidates.as("300", Integer.class)).isEmpty(),
                () -> assertThat(Candidates.as(300, String.class)).isEmpty());
    }

    @Test
    void holdsNothingInAFieldOfAnotherType() {
        assertAll(
                () -> assertThat(Candidates.as(1, Boolean.class)).isEmpty(),
                () -> assertThat(Candidates.as(1, Object.class)).isEmpty(),
                () -> assertThat(Candidates.as(true, Integer.class)).isEmpty());
    }

    @Test
    void holdsTrueOrFalseInATrueOrFalseFieldWhoseCandidatesAreBothValues() {
        assertAll(
                () -> assertThat(Candidates.as(false, boolean.class)).contains(false),
                () -> assertThat(Candidates.with(Collections.emptyList(), Boolean.class)).containsExactly(true, false));
    }
}
