package io.github.fiftieshousewife.airgap.dialects.lexing;

import java.util.List;

// Where the bracket opened at a token closes: the index of its ), or the end if it never does.
final class Brackets {

    private Brackets() {
    }

    static int close(final List<Token> tokens, final int open) {
        int depth = 0;
        for (int at = open; at < tokens.size(); at++) {
            depth += depth(tokens.get(at));
            if (depth == 0) {
                return at;
            }
        }
        return tokens.size();
    }

    private static int depth(final Token token) {
        if (token.isSymbol("(")) {
            return 1;
        }
        return token.isSymbol(")") ? -1 : 0;
    }
}
