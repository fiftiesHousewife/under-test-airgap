package io.github.fiftieshousewife.airgap.dialects.lexing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import org.junit.jupiter.api.Test;

// Statements differing only in their values, spaces or comments have one shape and one id; any other difference, a
// different id. A dialect with no lexer rules has none, so its statements can't be shaped.
class ShapesTest {

    @Test
    void givesStatementsThatDifferOnlyInTheirValuesOneId() throws IOException {
        final LexerRules rules = LexerRules.named("postgresql");
        final String one = Literals.shape("SELECT a FROM t WHERE b = 'x'  AND c IN (1, 2)", rules).getId();
        final String other = Literals.shape("select a from t where b = 'yz' -- why\n AND c IN (3)", rules).getId();
        assertAll(
                () -> assertThat(one).hasSize(16).isEqualTo(Literals.shape("SELECT a FROM t WHERE b = '' AND c IN (9)",
                        rules).getId()),
                () -> assertThat(other).isNotEqualTo(one),
                () -> assertThat(Literals.shape(new String(new char[Literals.LONGEST + 1]).replace('\0', 'a'), rules)
                        .getDropped()).isEqualTo("too-long"),
                () -> assertThat(LexerRules.named("h2")).isNotNull(),
                () -> assertThat(LexerRules.named("db2")).isNull(),
                () -> assertThat(LexerRules.named("../postgresql")).isNull());
    }

    // A bound placeholder has no value; a string's quotes are dropped and a doubled quote made one; a typed literal's
    // value is its string's; a list of values made one long keeps its first
    @Test
    void keepsEachLiteralsValueByItsPlaceAmongThePlaceholders() throws IOException {
        assertThat(Literals.shape("SELECT a FROM t WHERE b = 'it''s' AND c = 300 AND d = ? AND e = DATE '2020-01-01'"
                + " AND f IN ('x', 'y')", LexerRules.named("postgresql")).getLiterals())
                .containsExactly("it's", "300", null, "2020-01-01", "x");
    }
}
