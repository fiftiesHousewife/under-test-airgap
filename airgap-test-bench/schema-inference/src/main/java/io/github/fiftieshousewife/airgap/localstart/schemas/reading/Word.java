package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import java.util.Set;

// One word of a statement's shape: a name (lowercased), a quoted name (as written, without its quotes), a placeholder,
// a number or a symbol. A keyword is a name that is never a column (see Keywords).
final class Word {

    enum Kind { NAME, QUOTED, PLACEHOLDER, NUMBER, SYMBOL }

    private final Kind kind;
    private final String written;

    Word(final Kind kind, final String text) {
        this.kind = kind;
        this.written = text;
    }

    String text() {
        return written;
    }

    boolean is(final String keywordOrSymbol) {
        return kind != Kind.QUOTED && written.equals(keywordOrSymbol);
    }

    boolean isIn(final Set<String> keywordsOrSymbols) {
        return kind != Kind.QUOTED && keywordsOrSymbols.contains(written);
    }

    boolean isPlaceholder() {
        return kind == Kind.PLACEHOLDER;
    }

    boolean isName() {
        return kind == Kind.QUOTED || (kind == Kind.NAME && !Keywords.isKeyword(written));
    }

    // What may come before an alias written without AS: a name, a closing bracket, a placeholder, a number or END
    boolean endsAnExpression() {
        return isName() || isValue() || is(")") || is("end");
    }

    private boolean isValue() {
        return isPlaceholder() || kind == Kind.NUMBER;
    }
}
