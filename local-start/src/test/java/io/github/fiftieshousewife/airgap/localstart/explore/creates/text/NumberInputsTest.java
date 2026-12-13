package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NumberInputsTest {

    @Test
    void findsTheFieldWhoseValueANumberFormatExceptionQuotes() {
        assertThat(NumberInputs.in("java.lang.NumberFormatException: For input string: \"ag57yc\"",
                Map.of("fromOfficeId", "ag57yc", "transferDescription", "agps8m"))).containsExactly("fromOfficeId");
    }

    @Test
    void findsTheFieldWhenTheJdkNamesTheRadixToo() {
        assertThat(NumberInputs.in("For input string: \"zz\" under radix 16", Map.of("colour", "zz")))
                .containsExactly("colour");
    }

    @Test
    void findsNoneWhenTheQuotedValueWasNotSent() {
        assertThat(NumberInputs.in("For input string: \"13 December 2026\"", Map.of("fromOfficeId", "ag57yc")))
                .isEmpty();
    }

    @Test
    void findsNoneWhenTheTryMetNoException() {
        assertThat(NumberInputs.in(null, Map.of("fromOfficeId", "ag57yc"))).isEmpty();
    }

    @Test
    void findsTheFieldASentenceSaysIsNotAValidDecimal() {
        assertThat(NumberInputs.named("Validation errors exist.\nThe parameter `transferAmount` has value: 2026-12-12"
                + " which is invalid decimal value for provided locale of [en].", List.of("transferAmount", "locale")))
                .containsExactly("transferAmount");
    }

    @Test
    void findsTheFieldASentenceSaysIsNotAValidNumber() {
        assertThat(NumberInputs.named("The parameter `entity` has value: m_loan which is not a valid number.",
                List.of("entity", "type"))).containsExactly("entity");
    }

    @Test
    void findsNoneInASentenceAboutAFieldMissing() {
        assertThat(NumberInputs.named("The parameter `transferAmount` is mandatory.", List.of("transferAmount")))
                .isEmpty();
    }
}
