package io.github.fiftieshousewife.airgap.dialects.lexing;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Set;

// One token of a statement: a word (a keyword, an identifier, a $1 parameter), a quoted identifier, a number, a
// string, a placeholder already there (?), or a symbol. A literal's kind says which placeholder it becomes.
@SuppressFBWarnings(value = "IMPROPER_UNICODE",
        justification = "SQL keywords, which are ASCII, compared ignoring case")
final class Token {

    enum Type { WORD, QUOTED, NUMBER, STRING, PLACEHOLDER, SYMBOL }

    private final Type type;
    private final String text;
    private final String kind;

    Token(final Type type, final String text, final String kind) {
        this.type = type;
        this.text = text;
        this.kind = kind;
    }

    Type getType() {
        return type;
    }

    String getText() {
        return text;
    }

    String getKind() {
        return kind;
    }

    boolean isWord(final String word) {
        return type == Type.WORD && text.equalsIgnoreCase(word);
    }

    boolean isSymbol(final String symbol) {
        return type == Type.SYMBOL && text.equals(symbol);
    }

    boolean isSymbolIn(final Set<String> symbols) {
        return type == Type.SYMBOL && symbols.contains(text);
    }

    boolean isName() {
        return type == Type.WORD || type == Type.QUOTED;
    }

    static Token placeholder(final String kind) {
        return new Token(Type.PLACEHOLDER, "?", kind);
    }

    // A literal made a placeholder of its kind, keeping its text as written
    static Token literal(final String kind, final String text) {
        return new Token(Type.PLACEHOLDER, text, kind);
    }
}
