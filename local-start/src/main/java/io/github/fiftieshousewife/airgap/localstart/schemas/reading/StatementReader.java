package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import java.util.List;

/**
 * Reads what a statement's shape, as the agent records it, says of the tables it reaches (see {@link ReadStatement}).
 * Written for the shapes of ordinary applications' statements, not as a whole SQL parser: what it can't place, it
 * leaves out, and the schema it helps guess is checked by running the statements on it.
 */
public final class StatementReader {

    private StatementReader() {
    }

    /**
     * @param shape a statement's shape: every literal a ?, comments dropped
     * @return what it says of the tables it reaches
     */
    public static ReadStatement read(final String shape) {
        final List<Word> words = Words.of(shape);
        final ReadStatement read = new ReadStatement(Words.at(words, 0).text());
        new Tables(words, read).find();
        new Columns(words, read).find();
        new Comparisons(words, read).find();
        new Inserts(words, read).find();
        new Keys(words, read).find();
        return read;
    }
}
