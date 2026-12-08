package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Optional;
import org.junit.jupiter.api.Test;

// The ladder of rules a sent value is matched to a bound one by, the first that explains it
class RuleTest {

    @Test
    void choosesTheFirstRuleThatExplainsEachChange() {
        assertAll(
                () -> assertThat(Rule.explaining("7919", "7919")).contains(Rule.EXACT),
                () -> assertThat(Rule.explaining("042", "42")).contains(Rule.NUMERIC),
                () -> assertThat(Rule.explaining(" Ab ", "AB")).contains(Rule.CASE_AND_TRIMMING),
                () -> assertThat(Rule.explaining("04 March 2009", "2009-03-04 00:00:00.0")).contains(Rule.DATE),
                () -> assertThat(Rule.explaining("2009-03-04T10:00", "2009-03-04")).contains(Rule.DATE),
                () -> assertThat(Rule.explaining("ab", "%ab%")).contains(Rule.WRAPPED_FOR_LIKE),
                () -> assertThat(Rule.explaining("1,2", "2")).contains(Rule.SPREAD_INTO_A_LIST),
                () -> assertThat(Rule.explaining("true", "Y")).contains(Rule.TRUE_OR_FALSE),
                () -> assertThat(Rule.explaining("secret", "5ebe2294ecd0e0f08eab7690d2a6ee69")).contains(Rule.HASH));
    }

    @Test
    void explainsNothingWithAnEmptyValueOrNone() {
        assertAll(
                () -> assertThat(Rule.explaining("", "")).isEqualTo(Optional.empty()),
                () -> assertThat(Rule.explaining("ab", null)).isEqualTo(Optional.empty()),
                () -> assertThat(Rule.explaining("ab", "cd")).isEqualTo(Optional.empty()));
    }

    @Test
    void writesItsNameInWords() {
        assertThat(Rule.WRAPPED_FOR_LIKE.named()).isEqualTo("wrapped for like");
    }
}
