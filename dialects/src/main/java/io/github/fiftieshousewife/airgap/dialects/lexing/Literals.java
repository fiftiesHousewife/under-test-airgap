package io.github.fiftieshousewife.airgap.dialects.lexing;

import java.util.List;
import java.util.regex.Pattern;

/**
 * A statement's shape, with no value it held: every string, number and typed literal made a {@code ?}, comments
 * dropped, lists of values made one long. A statement is dropped, and only why kept, if it can't be read to its end,
 * if it is longer than 64 KiB, or if it may hold a credential where no quotes mark it as a value (Oracle's
 * {@code IDENTIFIED BY secret}, or {@code CONNECT user/"secret"}, whose double quotes Postgres reads as a name's), so
 * nothing recorded from it can hold data.
 */
public final class Literals {

    static final int LONGEST = 64 * 1024;
    private static final Pattern CREDENTIALS = Pattern.compile("(?i)^\\s*CONNECT\\b|\\b(?:CREATE|ALTER)\\s+(?:USER|ROLE|LOGIN)\\b"
            + "|\\bIDENTIFIED\\s+(?:BY|WITH)\\b|\\bSET\\s+PASSWORD\\b|\\bPASSWORD\\s*=|\\bWITH\\s+(?:ENCRYPTED\\s+)?"
            + "PASSWORD\\b");

    private Literals() {
    }

    /**
     * @param sql a statement as the application sent it
     * @param rules how its dialect writes literals, or null for a dialect with none, whose statements are dropped
     * @return its shape, or why it was dropped
     */
    public static Shape shape(final String sql, final LexerRules rules) {
        if (rules == null) {
            return Shape.dropped("no-lexer");
        }
        if (sql.length() > LONGEST) {
            return Shape.dropped("too-long");
        }
        if (CREDENTIALS.matcher(sql).find()) {
            return Shape.dropped("credentials");
        }
        final List<Token> tokens = Tokenizer.tokens(sql, rules);
        return tokens == null ? Shape.dropped("unlexable") : Shaper.shape(tokens, rules);
    }
}
