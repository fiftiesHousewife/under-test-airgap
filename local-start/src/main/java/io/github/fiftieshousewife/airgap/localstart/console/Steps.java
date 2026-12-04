package io.github.fiftieshousewife.airgap.localstart.console;

import java.util.List;
import java.util.function.Consumer;

/**
 * The loop's progress as it goes: a heading for each start, what happened in it indented below, then how the loop
 * ended. Plain text, printed once, so a CI log keeps it as it is.
 */
public final class Steps implements Progress {

    private static final int BAR_MARKS = 15;
    private static final String INDENT = "  ";

    private final Consumer<String> out;

    /** @param out where each line goes, such as the build's log */
    public Steps(final Consumer<String> out) {
        this.out = out;
    }

    @Override
    public void began(final int start) {
        out.accept("launch " + start);
    }

    @Override
    public void row(final String text) {
        for (final String line : text.split("\n")) {
            out.accept(INDENT + line);
        }
    }

    @Override
    public void bar(final String label, final double share, final String text) {
        final int filled = (int) Math.max(0, Math.min(BAR_MARKS, Math.round(BAR_MARKS * share)));
        row(label + " [" + repeat('#', filled) + repeat('-', BAR_MARKS - filled) + "] " + text);
    }

    @Override
    public void ended(final String title, final List<String> rows) {
        if (rows.isEmpty()) {
            out.accept(title);
            return;
        }
        final String[] first = rows.get(0).split("\n", 2);
        out.accept(first[0]);
        if (first.length > 1) {
            row(first[1]);
        }
        rows.subList(1, rows.size()).forEach(this::row);
    }

    private static String repeat(final char mark, final int times) {
        final StringBuilder marks = new StringBuilder();
        for (int i = 0; i < times; i++) {
            marks.append(mark);
        }
        return marks.toString();
    }
}
