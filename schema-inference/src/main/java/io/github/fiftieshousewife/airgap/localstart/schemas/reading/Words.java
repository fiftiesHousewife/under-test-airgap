package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// Splits a statement's shape, as the agent records it (every literal already a ?, comments dropped), into words.
final class Words {

    private static final String QUOTES = "\"`[";
    private static final Word NONE = new Word(Word.Kind.SYMBOL, "");
    private static final Set<String> PAIRS = new HashSet<>(Arrays.asList("<=", ">=", "<>", "!=", "||", "::"));

    private Words() {
    }

    // The word at a position, or an empty symbol before the first or after the last
    static Word at(final List<Word> words, final int at) {
        return at >= 0 && at < words.size() ? words.get(at) : NONE;
    }

    static int indexOf(final List<Word> words, final String keyword, final int from) {
        for (int at = Math.max(from, 0); at < words.size(); at++) {
            if (words.get(at).is(keyword)) {
                return at;
            }
        }
        return -1;
    }

    static List<Word> of(final String sql) {
        final List<Word> words = new ArrayList<>();
        int at = 0;
        while (at < sql.length()) {
            at = next(sql, at, words);
        }
        return words;
    }

    private static int next(final String sql, final int at, final List<Word> words) {
        final char c = sql.charAt(at);
        if (Character.isWhitespace(c)) {
            return at + 1;
        }
        if (isNameStart(c)) {
            return name(sql, at, words);
        }
        if (QUOTES.indexOf(c) >= 0) {
            return quoted(sql, at, words);
        }
        return Character.isDigit(c) ? number(sql, at, words) : symbol(sql, at, words);
    }

    private static boolean isNameStart(final char c) {
        return Character.isLetter(c) || c == '_' || c == '$';
    }

    private static boolean isNamePart(final char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '$';
    }

    private static int name(final String sql, final int at, final List<Word> words) {
        int end = at;
        while (end < sql.length() && isNamePart(sql.charAt(end))) {
            end++;
        }
        words.add(new Word(Word.Kind.NAME, sql.substring(at, end).toLowerCase(Locale.ROOT)));
        return end;
    }

    private static int quoted(final String sql, final int at, final List<Word> words) {
        final char close = sql.charAt(at) == '[' ? ']' : sql.charAt(at);
        final int end = sql.indexOf(close, at + 1);
        final int stop = end < 0 ? sql.length() : end;
        words.add(new Word(Word.Kind.QUOTED, sql.substring(at + 1, stop)));
        return stop + 1;
    }

    private static int number(final String sql, final int at, final List<Word> words) {
        int end = at;
        while (end < sql.length() && (Character.isDigit(sql.charAt(end)) || sql.charAt(end) == '.')) {
            end++;
        }
        words.add(new Word(Word.Kind.NUMBER, sql.substring(at, end)));
        return end;
    }

    private static int symbol(final String sql, final int at, final List<Word> words) {
        final String pair = sql.substring(at, Math.min(at + 2, sql.length()));
        final String text = PAIRS.contains(pair) ? pair : sql.substring(at, at + 1);
        words.add(new Word("?".equals(text) ? Word.Kind.PLACEHOLDER : Word.Kind.SYMBOL, text));
        return at + text.length();
    }
}
