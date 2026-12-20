package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Comparing;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Thrown;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

class ComparingTest {

    @Test
    @DisplayName("Numbers of different types are equal when their values are")
    void comparesNumbersByValue() {
        assertAll(
                () -> assertThat(Comparing.compare("==", 1, 1L)).isEqualTo(true),
                () -> assertThat(Comparing.compare("==", 1, 1.0)).isEqualTo(true),
                () -> assertThat(Comparing.compare("!=", 2, 1L)).isEqualTo(true));
    }

    @Test
    @DisplayName("A boolean compares as 1 or 0, and a character as its code")
    void normalisesBooleansAndCharacters() {
        assertAll(
                () -> assertThat(Comparing.compare("==", true, 1)).isEqualTo(true),
                () -> assertThat(Comparing.compare("==", false, 0)).isEqualTo(true),
                () -> assertThat(Comparing.compare("==", 'a', 97)).isEqualTo(true));
    }

    @Test
    @DisplayName("Each ordering holds or not by the numbers' values")
    void ordersNumbers() {
        assertAll(
                () -> assertThat(Comparing.compare("<", 1, 2)).isEqualTo(true),
                () -> assertThat(Comparing.compare("<=", 2, 2)).isEqualTo(true),
                () -> assertThat(Comparing.compare(">", 1, 2)).isEqualTo(false),
                () -> assertThat(Comparing.compare(">=", 1, 2)).isEqualTo(false));
    }

    @Test
    @DisplayName("An ordering of text, or an operator not known, is undecided")
    void leavesOtherComparisonsUndecided() {
        assertAll(
                () -> assertThat(Comparing.compare("<", "a", "b")).isSameAs(Solve.UNKNOWN),
                () -> assertThat(Comparing.compare("cmp", 1, 2)).isSameAs(Solve.UNKNOWN));
    }

    @Test
    @DisplayName("A comparison with a thrown exception is undecided")
    void leavesAThrownExceptionUndecided() {
        assertThat(Comparing.compare("==", new Thrown(new IllegalStateException()), 1))
                .isSameAs(Solve.UNKNOWN);
    }

    @Test
    @DisplayName("Decimal numbers are the same value whatever their scale")
    void comparesDecimalsByValue() {
        assertAll(
                () -> assertThat(Comparing.sameValue(1, 1.0)).isTrue(),
                () -> assertThat(Comparing.sameValue(1.5, 1)).isFalse(),
                () -> assertThat(Comparing.sameValue("a", "a")).isTrue());
    }
}
