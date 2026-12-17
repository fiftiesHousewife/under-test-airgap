package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ComparedPathsTest {

    private static final String LOOKUP = "LoanType.fromName:40";
    private static final String FUTURE = "Accounts.validate:52";

    private static final Map<String, String> BODY = sentBody();

    @Test
    @DisplayName("A comparison read by a getter of a property the body lacks is no field's, whatever it holds")
    void tiesAnotherPropertysComparisonToNoField() {
        assertThat(FieldOfComparison.byValue(compared("getIncludeOutstandingAmount", "8803199", "0"), BODY)).isEmpty();
    }

    @Test
    @DisplayName("True or false, compared everywhere, ties a comparison to no field by its value")
    void tiesABooleanToNoField() {
        assertThat(FieldOfComparison.byValue(compared("get", "true"), BODY)).isEmpty();
    }

    @Test
    @DisplayName("A whole number below 100, as a loop compares its counter with, ties a comparison to no field")
    void tiesASmallNumberToNoField() {
        assertThat(FieldOfComparison.byValue(new Comparison("ints", null, Arrays.asList("1", "4"),
                Collections.emptyList(), Outcome.NONE), Map.of("id", "1", "name", "a3k9"))).isEmpty();
    }

    @Test
    @DisplayName("A comparison with a constant, or read by the getter of a field sent, is the field sent its value")
    void tiesAValueSentToItsField() {
        assertAll(
                () -> assertThat(FieldOfComparison.byValue(compared("ZERO", "8803199", "0"), BODY))
                        .contains("entityId"),
                () -> assertThat(FieldOfComparison.byValue(compared("getEntityId", "8803199", "0"), BODY))
                        .contains("entityId"));
    }

    private static Comparison compared(final String read, final String... values) {
        return new Comparison("compareTo", read, Arrays.asList(values), Collections.emptyList(), Outcome.NONE);
    }

    private static Map<String, String> sentBody() {
        final Map<String, String> body = new LinkedHashMap<>();
        body.put("entityId", "8803199");
        body.put("manualEntriesAllowed", "true");
        return body;
    }

    @Test
    @DisplayName("A regular expression a field was matched with is its pattern, and no value to try")
    void givesTheExpressionAFieldWasMatchedWithAsItsPattern() {
        assertThat(ComparedPaths.byKeyword(List.of(new Comparison("matches", null,
                Arrays.asList("extra_details", "^[a-zA-Z][a-zA-Z0-9_]{0,48}$"), Collections.emptyList(), Outcome.NONE)),
                Map.of("datatableName", "extra_details")))
                .containsExactly(Map.entry("datatableName",
                        Map.of("pattern", List.of("^[a-zA-Z][a-zA-Z0-9_]{0,48}$"))));
    }

    @Test
    @DisplayName("A lookup of an enum's constants by name that stops at the one sent keeps it beside the others")
    void keepsTheValueSentWhereTheCodeFoundItEqualToOneOfItsConstants() {
        assertThat(ComparedPaths.byKeyword(List.of(
                new Comparison("equals", null, List.of("invalid", "individual"), Collections.emptyList(),
                        new Outcome(LOOKUP, null, "false")),
                new Comparison("equals", null, List.of("individual", "individual"), Collections.emptyList(),
                        new Outcome(LOOKUP, null, "true"))),
                Map.of("loanType", "individual")))
                .isEqualTo(Map.of("loanType", Map.of("examples", List.of("invalid", "individual"))));
    }

    @Test
    @DisplayName("A value sent found equal only to itself, as a name to a row's own, gives no value to try")
    void givesNothingForAValueFoundEqualOnlyToItself() {
        assertThat(ComparedPaths.byKeyword(List.of(
                new Comparison("equals", "getName", List.of("a3k9x", "a3k9x"), Collections.emptyList(), Outcome.NONE)),
                Map.of("name", "a3k9x"))).isEmpty();
    }

    @Test
    @DisplayName("Two whole numbers ordered, as an id checked to be above zero, are a bound and give no value to try")
    void givesNothingForTwoWholeNumbersOrdered() {
        assertThat(ComparedPaths.byKeyword(List.of(
                new Comparison("intOrder", null, List.of("6268439", "1"), Collections.emptyList(), Outcome.NONE)),
                Map.of("productId", "6268439"))).isEmpty();
    }

    @Test
    @DisplayName("A value past a date's ordering the try didn't pass keeps the side of each ordering it passed")
    void offersOnlyValuesPastTheOrderingNotPassedThatKeepTheSideOfEachPassedOne() {
        assertThat(ComparedPaths.byKeyword(new TriedComparisons(List.of(
                new Comparison("isAfter", "submittedOnDate", List.of("2011-03-01", "2026-12-17"),
                        Collections.emptyList(), new Outcome(FUTURE, null, "false")),
                new Comparison("isAfter", "submittedOnDate", List.of("2011-03-04", "2011-03-01"),
                        Collections.emptyList(), new Outcome("Accounts.validate:58", null, "true"))),
                Set.of(FUTURE), new PlacedFields()),
                Map.of("submittedOnDate", "2011-03-01")))
                .isEqualTo(Map.of("submittedOnDate", Map.of("examples", List.of("2011-03-05"))));
    }

    @Test
    @DisplayName("Where no value past a date's last ordering keeps the earlier ones' side, values past each follow")
    void offersValuesPastEachOrderingWhereTheLastOneSeemsToHavePassed() {
        assertThat(ComparedPaths.byKeyword(List.of(
                new Comparison("isAfter", "submittedOnDate", List.of("2026-12-19", "2026-12-17"),
                        Collections.emptyList(), Outcome.NONE),
                new Comparison("isAfter", "submittedOnDate", List.of("2011-03-04", "2026-12-19"),
                        Collections.emptyList(), Outcome.NONE)),
                Map.of("submittedOnDate", "2026-12-19")))
                .isEqualTo(Map.of("submittedOnDate", Map.of("examples", List.of("2026-12-16", "2011-03-03"))));
    }

    @Test
    @DisplayName("A comparison at a place the try passed gives no value to try")
    void givesNothingForAComparisonAtAPlacePassed() {
        assertThat(ComparedPaths.byKeyword(new TriedComparisons(List.of(
                new Comparison("equals", null, List.of("LOAN", "SAVINGS"), Collections.emptyList(),
                        new Outcome(FUTURE, null, "false"))), Set.of(FUTURE), new PlacedFields()),
                Map.of("type", "LOAN"))).isEmpty();
    }

    @Test
    @DisplayName("A value found equal beside a comparison of another read, as a duplicate's check, isn't kept")
    void keepsNoValueFoundEqualBesideAComparisonOfAnotherRead() {
        assertThat(ComparedPaths.byKeyword(List.of(
                new Comparison("equals", "getName", List.of("admin", "a3k9x"), Collections.emptyList(), Outcome.NONE),
                new Comparison("equals", null, List.of("a3k9x", "a3k9x"), Collections.emptyList(), Outcome.NONE)),
                Map.of("name", "a3k9x")))
                .isEqualTo(Map.of("name", Map.of("examples", List.of("admin"))));
    }
}
