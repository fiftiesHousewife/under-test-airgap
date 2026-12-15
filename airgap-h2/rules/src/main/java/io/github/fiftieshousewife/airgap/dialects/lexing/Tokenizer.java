package io.github.fiftieshousewife.airgap.dialects.lexing;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A statement split into tokens, comments and spaces dropped; null if it can't be read to its end (a string, quoted
// identifier or comment never closed), so a statement is never kept with what may be a value inside it.
@SuppressFBWarnings(value = {"IMPROPER_UNICODE", "REDOS"},
        justification = "SQL keywords, which are ASCII, compared ignoring case; each pattern"
                + " reads one statement the application itself sent, on the developer's own machine")
final class Tokenizer {

    private static final Pattern DOLLAR_TAG = Pattern.compile("\\$(?:[A-Za-z_][A-Za-z_0-9]*)?\\$");
    private static final Pattern NUMBER = Pattern.compile("(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][+-]?\\d+)?");
    private static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z_0-9$]*|\\$\\d+");
    private static final String[] SYMBOLS = {"->>", "#>>", "::", "<=", ">=", "<>", "!=", "||", "->", "#>", "@>", "<@",
        ":="};

    private final String sql;
    private final LexerRules rules;
    private final List<Token> found = new ArrayList<>();
    private int at;

    private Tokenizer(final String sql, final LexerRules rules) {
        this.sql = sql;
        this.rules = rules;
    }

    static List<Token> tokens(final String sql, final LexerRules rules) {
        final Tokenizer tokenizer = new Tokenizer(sql, rules);
        while (tokenizer.at < sql.length()) {
            final int end = tokenizer.read(sql.charAt(tokenizer.at));
            if (end < 0) {
                return null;
            }
            tokenizer.at = end;
        }
        return tokenizer.found;
    }

    // Where what begins here ends, having added its token; -1 if it never ends
    private int read(final char first) {
        if (Character.isWhitespace(first)) {
            return at + 1;
        }
        if (isLineComment(first)) {
            final int end = sql.indexOf('\n', at);
            return end < 0 ? sql.length() : end + 1;
        }
        return sql.startsWith("/*", at) ? Strings.blockCommentEnd(sql, at) : token(first);
    }

    private boolean isLineComment(final char first) {
        return sql.startsWith("--", at) || first == '#' && rules.hasHashComments() && !sql.startsWith("#>", at);
    }

    private int token(final char first) {
        if (first == '\'') {
            return string(at, rules.hasBackslashStrings());
        }
        if (first == '"' || first == '`') {
            return quoted(first);
        }
        return first == '$' ? dollar() : numberOrWord();
    }

    // A name in double quotes or backticks; or, where the dialect writes strings in double quotes, a string
    private int quoted(final char first) {
        return first == '"' && rules.hasDoubleQuotedStrings() ? string(at, rules.hasBackslashStrings())
                : add(Token.Type.QUOTED, Strings.quotedEnd(sql, at), null);
    }

    private int dollar() {
        final String tag = rules.hasDollarQuotes() ? matched(DOLLAR_TAG) : "";
        return tag.isEmpty() ? word() : string(Strings.dollarQuotedEnd(sql, at, tag));
    }

    private int numberOrWord() {
        final String number = matched(NUMBER);
        return number.isEmpty() ? word() : add(Token.Type.NUMBER, at + number.length(), null);
    }

    private int word() {
        final String word = matched(NAME);
        if (word.isEmpty()) {
            return symbol();
        }
        final int quote = quoteAfter(word, at + word.length());
        return quote < 0 ? add(Token.Type.WORD, at + word.length(), null)
                : string(quote, rules.escapes(word) || rules.hasBackslashStrings());
    }

    // Where a string the word begins starts, or -1: E'..' and the like, N'..', B'..', X'..', U&'..'
    private int quoteAfter(final String word, final int after) {
        if (sql.startsWith("'", after) && isPrefix(word)) {
            return after;
        }
        return "U".equalsIgnoreCase(word) && sql.startsWith("&'", after) ? after + 1 : -1;
    }

    private boolean isPrefix(final String word) {
        return rules.escapes(word) || word.length() == 1 && "NnBbXx".indexOf(word.charAt(0)) >= 0;
    }

    private int symbol() {
        for (final String symbol : SYMBOLS) {
            if (sql.startsWith(symbol, at)) {
                return add(Token.Type.SYMBOL, at + symbol.length(), null);
            }
        }
        final boolean placeholder = sql.charAt(at) == '?';
        return add(placeholder ? Token.Type.PLACEHOLDER : Token.Type.SYMBOL, at + 1, placeholder ? "param" : null);
    }

    private int string(final int quote, final boolean backslashes) {
        return string(Strings.stringEnd(sql, quote, backslashes));
    }

    private int string(final int end) {
        return end < 0 ? -1 : add(Token.Type.STRING, end, "string");
    }

    private int add(final Token.Type type, final int end, final String kind) {
        if (end < 0) {
            return -1;
        }
        found.add(new Token(type, sql.substring(at, end), kind));
        return end;
    }

    // What the pattern matches here, or "" if nothing: none of the patterns matches no text
    private String matched(final Pattern pattern) {
        final Matcher matcher = pattern.matcher(sql).region(at, sql.length());
        return matcher.lookingAt() ? matcher.group() : "";
    }
}
