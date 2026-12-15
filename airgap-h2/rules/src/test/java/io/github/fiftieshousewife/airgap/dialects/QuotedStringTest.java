package io.github.fiftieshousewife.airgap.dialects;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class QuotedStringTest {

    private static String hidden(final String sql) {
        final Strings strings = Strings.hidden(sql);
        return strings.restored(strings.getText());
    }

    @Test
    void makesAnOrdinaryStringOfEachAlternativeQuoting() {
        assertAll(
                () -> assertEquals("SELECT 'it''s'", hidden("SELECT q'[it's]'")),
                () -> assertEquals("'a' || 'b' || 'c' || 'd'", hidden("q'{a}' || Q'<b>' || q'(c)' || q'!d!'")),
                () -> assertEquals("N'x'", hidden("Nq'#x#'")),
                () -> assertEquals("('x')", hidden("(q'|x|')")));
    }

    @Test
    void leavesAQuoteAfterAWordEndingInQAsItIs() {
        assertAll(
                () -> assertEquals("seq'a'", hidden("seq'a'")),
                () -> assertEquals("inq'[a]'", hidden("inq'[a]'")),
                () -> assertEquals("_q'[a]'", hidden("_q'[a]'")),
                () -> assertEquals("$q'[a]'", hidden("$q'[a]'")),
                () -> assertEquals("#q'[a]'", hidden("#q'[a]'")),
                () -> assertEquals("1q'[a]'", hidden("1q'[a]'")));
    }

    @Test
    void leavesAnUnclosedOrShortQuotingAsItIs() {
        assertAll(
                () -> assertEquals("q'[a", hidden("q'[a")),
                () -> assertEquals("q'", hidden("q'")),
                () -> assertEquals("q'[", hidden("q'[")),
                () -> assertEquals("'it''s' x", hidden("'it''s' x")),
                () -> assertEquals("'open", hidden("'open")));
    }

    @Test
    void marksWhereEachStringBeginsAndEnds() {
        final QuotedString quoted = QuotedString.at("x q'[a]' y", 3);
        assertAll(
                () -> assertEquals(2, quoted.from),
                () -> assertEquals(8, quoted.end),
                () -> assertEquals("'a'", quoted.text));
    }
}
