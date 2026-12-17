package io.github.fiftieshousewife.airgap.testbench.openapi.errors;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MessageLimitsTest {

    private static String error(final String field, final String message, final String args) {
        return String.format(Locale.ROOT, "{\"errors\": [{\"parameterName\": \"%s\", \"defaultUserMessage\":"
                + " \"%s\", \"args\": %s}]}", field, message, args);
    }

    @Test
    @DisplayName("A message's lower bound is a minimum, not a closed set of that one value")
    void readsALowerBoundAsAMinimum() {
        final String response = error("rate", "The parameter `rate` must be greater than or equal to 0.",
                "[{\"value\": -0.1}, {\"value\": 0}]");
        assertThat(MessageLimits.of(response, Map.of("rate", "-0.1")))
                .isEqualTo(Map.of("rate", Map.of("minimum", "0")));
    }

    @Test
    @DisplayName("A decimal maximum is read whole")
    void readsADecimalMaximum() {
        final String response = error("annualEir", "The parameter `annualEir` value 1.0E+13 must not be more than"
                + " maximum value 9999999999999.999999", "[]");
        assertThat(MessageLimits.of(response, Map.of("annualEir", "1")))
                .isEqualTo(Map.of("annualEir", Map.of("maximum", "9999999999999.999999")));
    }

    @Test
    @DisplayName("A range gives both bounds, and greater than a number an exclusive minimum")
    void readsARangeAndAnExclusiveBound() {
        final String response = "{\"errors\": [{\"parameterName\": \"type\", \"defaultUserMessage\": \"The parameter"
                + " `type` must be between 1 and 5.\"}, {\"parameterName\": \"amount\", \"defaultUserMessage\": \"The"
                + " parameter `amount` must be greater than 0.\"}]}";
        assertThat(MessageLimits.of(response, Map.of("type", "9", "amount", "-1"))).isEqualTo(Map.of(
                "type", Map.of("minimum", "1", "maximum", "5"), "amount", Map.of("exclusiveMinimum", "0")));
    }

    @Test
    @DisplayName("A regular expression among the error's arguments is the field's pattern")
    void readsAPatternFromTheArguments() {
        final String response = error("password", "Password must be 12 to 50 characters long",
                "[{\"value\": \"password\"}, {\"value\": \"^(?=.*\\\\d).{12,50}$\"}]");
        assertThat(MessageLimits.of(response, Map.of("password", "password")))
                .isEqualTo(Map.of("password", Map.of("pattern", "^(?=.*\\d).{12,50}$")));
    }

    @Test
    @DisplayName("A field said not equal to another the request sent must equal it")
    void readsAFieldThatMustEqualAnother() {
        final String response = error("repeatPassword", "The parameter `repeatPassword` is not equal to password.",
                "[{\"value\": \"repeatPassword\"}, {\"value\": \"password\"}]");
        assertThat(MessageLimits.of(response, Map.of("password", "a", "repeatPassword", "b")))
                .isEqualTo(Map.of("repeatPassword", Map.of("sameAs", "password")));
    }

    @Test
    @DisplayName("A field said to be taken only in another case is one to leave out; a field limited otherwise isn't")
    void readsAFieldTakenOnlyInAnotherCase() {
        final String response = "{\"errors\": [{\"parameterName\": \"firstRepaymentDayOfMonth\","
                + " \"userMessageGlobalisationCode\": \"validation.msg.loanproduct.firstRepaymentDayOfMonth.supported"
                + ".only.for.semi.monthly.repayment.frequency\"}, {\"parameterName\": \"amortizationDays\","
                + " \"defaultUserMessage\": \"Amortization days can be set only when the type is NUMBER_OF_DAYS\"},"
                + " {\"parameterName\": \"code\", \"defaultUserMessage\": \"The code may only contain digits\"}]}";
        assertThat(MessageLimits.takenOnlyOtherwise(response, Map.of("firstRepaymentDayOfMonth", "1",
                "amortizationDays", "1", "code", "x"))).containsExactly("firstRepaymentDayOfMonth", "amortizationDays");
    }

    @Test
    @DisplayName("An argument ending in a dollar sign with no sign of a regular expression is no pattern")
    void readsNoPatternFromAnAmount() {
        assertThat(MessageLimits.of(error("price", "The price is wrong", "[{\"value\": \"100$\"}]"),
                Map.of("price", "100$"))).isEmpty();
    }

    @Test
    @DisplayName("A field valid only if a bound holds is no field to leave out")
    void readsNoFieldToLeaveOutFromABound() {
        assertThat(MessageLimits.takenOnlyOtherwise(error("amount", "The parameter `amount` is valid only if greater"
                + " than 0", "[]"), Map.of("amount", "0"))).isEmpty();
    }
}
