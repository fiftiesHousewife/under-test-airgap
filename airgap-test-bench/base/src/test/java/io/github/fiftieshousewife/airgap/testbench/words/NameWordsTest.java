package io.github.fiftieshousewife.airgap.testbench.words;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import org.junit.jupiter.api.Test;

class NameWordsTest {

    @Test
    void splitsANameAsAPersonReadsIt() {
        assertAll(
                () -> assertThat(NameWords.of("createGLClosure")).isEqualTo(List.of("create", "GL", "Closure")),
                () -> assertThat(NameWords.of("delivery_date")).isEqualTo(List.of("delivery", "date")),
                () -> assertThat(NameWords.of("loan.termInMonths")).isEqualTo(List.of("loan", "term", "In", "Months")),
                () -> assertThat(NameWords.of("items[0].unit-price")).isEqualTo(List.of("items", "0", "unit", "price")),
                () -> assertThat(NameWords.of("officeId2")).isEqualTo(List.of("office", "Id2")));
    }

    @Test
    void speaksANameInSmallLetters() {
        assertThat(NameWords.spoken(" RetrieveAnAccountingClosure ")).isEqualTo("retrieve an accounting closure");
    }

    @Test
    void splitsEachNameOnce() {
        assertThat(NameWords.of("loan.termInMonths")).isSameAs(NameWords.of("loan.termInMonths"));
    }
}
