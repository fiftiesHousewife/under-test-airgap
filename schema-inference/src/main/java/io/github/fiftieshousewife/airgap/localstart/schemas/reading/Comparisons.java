package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

// Finds the column each placeholder is compared with (status = ?, name LIKE ?, id IN (?), total BETWEEN ? AND ?,
// SET total = ?), and how, with not before a negated one; and the columns compared with each other
// (o.customer_id = c.id), which may be joins. A placeholder compared with nothing, or written into an INSERT's values,
// is left to Inserts.
final class Comparisons {

    private static final Map<String, String> HOW = new HashMap<>();

    static {
        Stream.of("=", "<>", "!=", "<", ">", "<=", ">=").forEach(operator -> HOW.put(operator, operator));
        HOW.put("like", "like");
        HOW.put("ilike", "like");
        HOW.put("in", "in");
        HOW.put("between", "between");
    }

    private final List<Word> words;
    private final ReadStatement read;

    Comparisons(final List<Word> words, final ReadStatement read) {
        this.words = words;
        this.read = read;
    }

    void find() {
        int placeholder = 0;
        for (int at = 0; at < words.size(); at++) {
            final Word word = words.get(at);
            if (word.isPlaceholder()) {
                compared(at, placeholder++);
            } else if (word.is("=")) {
                join(at);
            }
        }
    }

    private void compared(final int at, final int placeholder) {
        int before = at - 1;
        while (Words.at(words, before).is("(")) {
            before--;
        }
        final boolean negated = Words.at(words, before - 1).is("not");
        final String how = howOf(Words.at(words, before), negated);
        final Reference reference = read.referenceAt(negated ? before - 2 : before - 1);
        if (how != null && reference != null) {
            read.addComparison(new Comparison(reference, placeholder, how));
        }
    }

    private static String howOf(final Word operator, final boolean negated) {
        final String how = operator.isName() ? null : HOW.get(operator.text());
        return how != null && negated ? "not " + how : how;
    }

    private void join(final int at) {
        final Reference left = read.referenceAt(at - 1);
        final Reference right = read.referenceAt(Words.at(words, at + 2).is(".") ? at + 3 : at + 1);
        if (left != null && right != null) {
            read.addJoin(left, right);
        }
    }
}
