package io.github.fiftieshousewife.airgap.dialects.lexing;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// A statement's tokens with each literal a placeholder of its kind, keeping its text: a number, a string, or a typed
// literal where a type name comes before the string (INTERVAL '1 day'); but the numbers in a type's size are kept,
// since they say what the type is (VARCHAR(20), NUMERIC(10, 2)).
final class Shaper {

    private final List<Token> tokens;
    private final LexerRules rules;

    private Shaper(final List<Token> tokens, final LexerRules rules) {
        this.tokens = tokens;
        this.rules = rules;
    }

    static Shape shape(final List<Token> tokens, final LexerRules rules) {
        return Joining.joined(Collapsing.collapsed(new Shaper(tokens, rules).placeheld()));
    }

    private List<Token> placeheld() {
        final List<Token> placeheld = new ArrayList<>();
        int sizeEnd = -1;
        for (int each = 0; each < tokens.size(); each++) {
            sizeEnd = Math.max(sizeEnd, sizeEnd(each));
            placeheld.add(placeheld(each, each < sizeEnd));
        }
        return placeheld;
    }

    // Where a type's size, begun by the token after this one, ends; -1 if no size begins
    private int sizeEnd(final int at) {
        final Token token = tokens.get(at);
        if (at + 1 >= tokens.size() || !tokens.get(at + 1).isSymbol("(") || token.getType() != Token.Type.WORD
                || !rules.isSized(token.getText())) {
            return -1;
        }
        return Brackets.close(tokens, at + 1);
    }

    private Token placeheld(final int at, final boolean inSize) {
        final Token token = tokens.get(at);
        if (token.getType() == Token.Type.NUMBER) {
            return inSize ? token : Token.literal("number", token.getText());
        }
        return token.getType() == Token.Type.STRING ? Token.literal(stringKind(at), token.getText()) : token;
    }

    private String stringKind(final int at) {
        final Token before = at > 0 ? tokens.get(at - 1) : null;
        return before != null && before.getType() == Token.Type.WORD && rules.isTypedLiteral(before.getText())
                ? "typed:" + before.getText().toLowerCase(Locale.ROOT) : "string";
    }
}
