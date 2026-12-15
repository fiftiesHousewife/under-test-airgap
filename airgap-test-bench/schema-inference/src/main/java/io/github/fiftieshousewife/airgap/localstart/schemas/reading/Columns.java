package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import java.util.List;

// Finds the columns a statement names: each name that isn't a keyword, a table or its alias, a function (a name
// before a bracket), a type after ::, or a name given to a result (after AS, or straight after an expression, as in
// SELECT b.name title), with the column it names if the result is one. A name before a dot qualifies the column after
// it.
final class Columns {

    private final List<Word> words;
    private final ReadStatement read;

    Columns(final List<Word> words, final ReadStatement read) {
        this.words = words;
        this.read = read;
    }

    void find() {
        for (int at = 0; at < words.size(); at++) {
            if (!read.isTaken(at) && words.get(at).isName()) {
                at = name(at);
            }
        }
    }

    // Reads the name at a position, and gives the position of the last word it used
    private int name(final int at) {
        final Word next = Words.at(words, at + 1);
        if (next.is("(") || Words.at(words, at - 1).is("::")) {
            return at;
        }
        if (next.is(".")) {
            return qualified(at);
        }
        final String name = words.get(at).text();
        if (isResultName(at)) {
            read.addResultName(name, resultColumn(at));
        } else {
            read.addReference(at, new Reference(null, name));
        }
        return at;
    }

    private int qualified(final int at) {
        final Word column = Words.at(words, at + 2);
        if (column.isName() && !Words.at(words, at + 3).is("(")) {
            read.addReference(at + 2, new Reference(words.get(at).text(), column.text()));
        }
        return at + 2;
    }

    // The column a result named at this position is, the word before its name or before AS, or null if it is no column
    private Reference resultColumn(final int at) {
        return read.referenceAt(at - (Words.at(words, at - 1).is("as") ? 2 : 1));
    }

    private boolean isResultName(final int at) {
        final Word before = Words.at(words, at - 1);
        return before.is("as") || before.endsAnExpression();
    }
}
