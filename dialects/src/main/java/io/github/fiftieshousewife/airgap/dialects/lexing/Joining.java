package io.github.fiftieshousewife.airgap.dialects.lexing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Tokens joined into a shape's text, each placeholder a ?, with the value of each literal made one; the same way
// whatever the spaces were: one space between tokens, none inside brackets or around a dot or a cast, none before a
// comma, and none between a name and its opening bracket.
final class Joining {

    private static final Set<String> NONE_AFTER = new HashSet<>(Arrays.asList("(", "[", ".", "::"));
    private static final Set<String> NONE_BEFORE = new HashSet<>(Arrays.asList(")", "]", ",", ".", "::"));

    private final StringBuilder text = new StringBuilder();
    private final List<String> placeholders = new ArrayList<>();
    private final List<String> literals = new ArrayList<>();

    private Joining() {
    }

    static Shape joined(final List<Token> tokens) {
        final Joining joining = new Joining();
        Token before = null;
        for (final Token token : tokens) {
            if (before != null && isSpaced(before, token)) {
                joining.text.append(' ');
            }
            joining.add(token);
            before = token;
        }
        return Shape.of(joining.text.toString(), joining.placeholders, joining.literals);
    }

    private void add(final Token token) {
        if (token.getType() == Token.Type.PLACEHOLDER) {
            text.append('?');
            placeholders.add(token.getKind());
            literals.add(valueOf(token));
        } else {
            text.append(token.getText());
        }
    }

    // A literal's value: a number as written, a string's text unquoted; null for a placeholder the statement had
    private static String valueOf(final Token placeholder) {
        if ("param".equals(placeholder.getKind())) {
            return null;
        }
        return "number".equals(placeholder.getKind()) ? placeholder.getText() : Strings.unquoted(placeholder.getText());
    }

    private static boolean isSpaced(final Token before, final Token after) {
        if (before.isSymbolIn(NONE_AFTER) || after.isSymbolIn(NONE_BEFORE)) {
            return false;
        }
        return !((after.isSymbol("(") || after.isSymbol("[")) && before.isName());
    }
}
