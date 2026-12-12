package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import java.util.ArrayList;
import java.util.List;

// Finds each column compared with true or false (deleted = false), or said to be NULL (closed_on IS NULL). A shape
// holds every other literal as a ?, its value not recorded, so those are the fixed values it still shows. A column
// said not to be NULL, or a comparison after NOT, is left out, as no one value meets it.
final class FixedConditions {

    private static final String NONE = "";

    private final List<Word> words;
    private final ReadStatement read;

    FixedConditions(final List<Word> words, final ReadStatement read) {
        this.words = words;
        this.read = read;
    }

    List<FixedCondition> find() {
        final List<FixedCondition> found = new ArrayList<>();
        for (int at = 2; at < words.size(); at++) {
            final String value = valueAt(at);
            final Reference column = read.referenceAt(at - 2);
            if (!NONE.equals(value) && column != null && !isNegated(at - 2)) {
                found.add(new FixedCondition(column, value));
            }
        }
        return found;
    }

    // The value the word at the index fixes the column two words before it to: true or false after =, null after IS,
    // or NONE
    private String valueAt(final int at) {
        final Word word = words.get(at);
        final Word before = words.get(at - 1);
        if (before.is("=") && isTrueOrFalse(word)) {
            return word.text();
        }
        return before.is("is") && word.is("null") ? null : NONE;
    }

    private static boolean isTrueOrFalse(final Word word) {
        return word.is("true") || word.is("false");
    }

    // Whether NOT comes before the column, or before its table's name or alias
    private boolean isNegated(final int columnAt) {
        final int start = Words.at(words, columnAt - 1).is(".") ? columnAt - 2 : columnAt;
        return Words.at(words, start - 1).is("not");
    }
}
