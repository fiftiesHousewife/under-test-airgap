package io.github.fiftieshousewife.airgap.dialects.lexing;

import java.util.ArrayList;
import java.util.List;

// Lists whose length depends on the values made one long, so statements differing only in how many values they hold
// have one shape: IN (?, ?, ?) is IN (?), and VALUES (..), (..) is its first row.
final class Collapsing {

    private Collapsing() {
    }

    static List<Token> collapsed(final List<Token> tokens) {
        final List<Token> collapsed = new ArrayList<>();
        int at = 0;
        while (at < tokens.size()) {
            collapsed.add(tokens.get(at));
            at = next(tokens, at, collapsed);
        }
        return collapsed;
    }

    // Where to go on from the token just added, having added the one list it begins, collapsed
    private static int next(final List<Token> tokens, final int at, final List<Token> collapsed) {
        if (!isBracketAfter(tokens, at)) {
            return at + 1;
        }
        final Token token = tokens.get(at);
        if (token.isWord("IN") && isPlaceholders(tokens, at + 1)) {
            collapsed.add(tokens.get(at + 1));
            collapsed.add(tokens.get(at + 2));
            return Brackets.close(tokens, at + 1);
        }
        return token.isWord("VALUES") ? firstRow(tokens, at + 1, collapsed) : at + 1;
    }

    private static boolean isBracketAfter(final List<Token> tokens, final int at) {
        return at + 1 < tokens.size() && tokens.get(at + 1).isSymbol("(");
    }

    // Whether the brackets opened here hold only placeholders, between commas
    private static boolean isPlaceholders(final List<Token> tokens, final int open) {
        final int close = Brackets.close(tokens, open);
        for (int at = open + 1; at < close; at++) {
            final Token.Type wanted = (at - open) % 2 != 0 ? Token.Type.PLACEHOLDER : Token.Type.SYMBOL;
            if (tokens.get(at).getType() != wanted) {
                return false;
            }
        }
        return close > open + 1 && close < tokens.size();
    }

    private static int firstRow(final List<Token> tokens, final int open, final List<Token> collapsed) {
        int close = Brackets.close(tokens, open);
        collapsed.addAll(tokens.subList(open, Math.min(close + 1, tokens.size())));
        while (isAnotherRow(tokens, close)) {
            close = Brackets.close(tokens, close + 2);
        }
        return close + 1;
    }

    private static boolean isAnotherRow(final List<Token> tokens, final int close) {
        return close + 2 < tokens.size() && tokens.get(close + 1).isSymbol(",") && tokens.get(close + 2).isSymbol("(");
    }
}
