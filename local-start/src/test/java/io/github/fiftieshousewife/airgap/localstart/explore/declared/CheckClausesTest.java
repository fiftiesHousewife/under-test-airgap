package io.github.fiftieshousewife.airgap.localstart.explore.declared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// Each form of CHECK clause the catalog writes, read as the values or bounds it allows; one of another form, none
class CheckClausesTest {

    @Test
    void readsAListOfValuesAndTheBoundsOfAComparisonOrARange() {
        assertAll(
                () -> assertThat(CheckClauses.of("\"STATUS\" IN('ACTIVE', 'CLOSED', 'O''NEIL')")).hasValueSatisfying(
                        declared -> assertThat(declared.getAllowed()).containsExactly("ACTIVE", "CLOSED", "O'NEIL")),
                () -> assertThat(CheckClauses.of("(\"AMOUNT\" > 0) AND (\"AMOUNT\" <= 1000)"))
                        .hasValueSatisfying(declared -> assertThat(declared.getLimits())
                                .containsEntry("exclusiveMinimum", "0").containsEntry("maximum", "1000")),
                () -> assertThat(CheckClauses.of("\"RATE\" BETWEEN 0.5 AND 25")).hasValueSatisfying(
                        declared -> assertThat(declared.getLimits()).containsEntry("minimum", "0.5")
                                .containsEntry("maximum", "25")));
    }

    @Test
    void readsNothingFromANegationAPatternOrNoClause() {
        assertAll(
                () -> assertThat(CheckClauses.of("\"KIND\" NOT IN('X')")).isEmpty(),
                () -> assertThat(CheckClauses.of("\"CODE\" LIKE 'A%'")).isEmpty(),
                () -> assertThat(CheckClauses.of(null)).isEmpty());
    }
}
