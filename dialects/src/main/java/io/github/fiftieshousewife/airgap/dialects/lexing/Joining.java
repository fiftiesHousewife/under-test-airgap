package io.github.fiftieshousewife.airgap.dialects.lexing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Tokens joined into a shape's text, the same way whatever the spaces were: one space between tokens, none inside
// brackets or around a dot or a cast, none before a comma, and none between a name and its opening bracket.
final class Joining {

    private static final Set<String> NONE_AFTER = new HashSet<>(Arrays.asList("(", "[", ".", "::"));
    private static final Set<String> NONE_BEFORE = new HashSet<>(Arrays.asList(")", "]", ",", ".", "::"));

    private Joining() {
    }

    static Shape joined(final List<Token> tokens) {
        final StringBuilder text = new StringBuilder();
        final List<String> placeholders = new ArrayList<>();
        Token before = null;
        for (final Token token : tokens) {
            if (before != null && isSpaced(before, token)) {
                text.append(' ');
            }
            text.append(token.getText());
            if (token.getType() == Token.Type.PLACEHOLDER) {
                placeholders.add(token.getKind());
            }
            before = token;
        }
        return Shape.of(text.toString(), placeholders);
    }

    private static boolean isSpaced(final Token before, final Token after) {
        if (before.isSymbolIn(NONE_AFTER) || after.isSymbolIn(NONE_BEFORE)) {
            return false;
        }
        return !((after.isSymbol("(") || after.isSymbol("[")) && before.isName());
    }
}
