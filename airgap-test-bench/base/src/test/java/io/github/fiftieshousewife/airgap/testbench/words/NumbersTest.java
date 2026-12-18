package io.github.fiftieshousewife.airgap.testbench.words;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class NumbersTest {

    @Test
    void readsAWholeOrDecimalNumberWithAMinusAndNothingElse() {
        assertAll(
                () -> assertThat(Numbers.isNumber("-12.50")).isTrue(),
                () -> assertThat(Numbers.isNumber("7")).isTrue(),
                () -> assertThat(Numbers.isNumber("+7")).isFalse(),
                () -> assertThat(Numbers.isNumber("1e3")).isFalse(),
                () -> assertThat(Numbers.isNumber("1,000")).isFalse(),
                () -> assertThat(Numbers.isNumber("1234567890123456789")).isFalse(),
                () -> assertThat(Numbers.isNumber(null)).isFalse());
    }

    @Test
    void givesTheNumberATextIs() {
        assertAll(
                () -> assertThat(Numbers.of("-12.50")).hasValue(new BigDecimal("-12.50")),
                () -> assertThat(Numbers.of("twelve")).isEmpty(),
                () -> assertThat(Numbers.of(null)).isEmpty());
    }
}
