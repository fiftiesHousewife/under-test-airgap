package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import java.util.List;

// Reads an INSERT's values: the columns it lists, if any, each placeholder written to one of them, and otherwise each
// value by its position, NULL or a placeholder. An INSERT ... SELECT has no values to read.
final class Inserts {

    private final List<Word> words;
    private final ReadStatement read;

    Inserts(final List<Word> words, final ReadStatement read) {
        this.words = words;
        this.read = read;
    }

    void find() {
        final int values = Words.indexOf(words, "values", 0);
        if (!"insert".equals(read.getKind()) || values < 0 || !Words.at(words, values + 1).is("(")) {
            return;
        }
        final int list = Words.indexOf(words, "(", Words.indexOf(words, "into", 0));
        if (list < values) {
            columns(list + 1);
        }
        values(values + 2);
    }

    private void columns(final int at) {
        for (int next = at; next < words.size() && !words.get(next).is(")"); next++) {
            final Word word = words.get(next);
            if (word.isName()) {
                read.getValues().addColumn(word.text());
            }
        }
    }

    // Each value from a position to the bracket that closes the list, split by the commas outside brackets
    private void values(final int at) {
        int depth = 0;
        int start = at;
        for (int next = at; next < words.size() && depth >= 0; next++) {
            final Word word = words.get(next);
            depth += depthChange(word);
            if (endsValue(word, depth)) {
                value(start, next);
                start = next + 1;
            }
        }
    }

    private static int depthChange(final Word word) {
        if (word.is("(")) {
            return 1;
        }
        return word.is(")") ? -1 : 0;
    }

    private static boolean endsValue(final Word word, final int depth) {
        return depth < 0 || depth == 0 && word.is(",");
    }

    private void value(final int start, final int end) {
        final Word word = words.get(start);
        final boolean single = end == start + 1;
        final Values values = read.getValues();
        if (single && word.isPlaceholder()) {
            final int placeholder = placeholdersBefore(start);
            if (values.count() < values.getColumns().size()) {
                read.addComparison(new Comparison(new Reference(null, values.getColumns().get(values.count())),
                        placeholder, "value"));
            }
            values.addValue(false, placeholder);
        } else {
            values.addValue(single && word.is("null"), null);
        }
    }

    private int placeholdersBefore(final int at) {
        int count = 0;
        for (int next = 0; next < at; next++) {
            count += words.get(next).isPlaceholder() ? 1 : 0;
        }
        return count;
    }
}
