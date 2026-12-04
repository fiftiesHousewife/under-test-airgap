package io.github.fiftieshousewife.airgap.localstart.console;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The loop's progress drawn in plain ASCII as it goes, a box a start and a box for how it ended, so it reads the same in
 * any terminal and in a CI log: no cursor movement and no colour, each line printed once, as it happens. A box is
 * opened when a start begins and closed when the next begins or the loop ends; a line too long for the box is wrapped.
 * A measure is drawn as a bar of fifteen marks, filled in proportion.
 */
public final class Boxes implements Progress {

    static final int WIDTH = 76;
    private static final int BAR = 15;
    private static final int INDENT = 2;

    private final Consumer<String> out;
    private boolean open;

    /** @param out where each line goes, such as the build's log */
    public Boxes(final Consumer<String> out) {
        this.out = out;
    }

    @Override
    public void began(final int start) {
        close();
        out.accept(top("start " + start));
        open = true;
    }

    @Override
    public void row(final String text) {
        for (final String line : text.split("\n")) {
            wrapped(line).forEach(each -> out.accept("| " + padded(each) + " |"));
        }
    }

    @Override
    public void bar(final String label, final int done, final int of, final String text) {
        final int filled = of <= 0 ? BAR : Math.min(BAR, Math.round(BAR * (float) done / of));
        row(padded(label, 8) + " [" + repeat('#', filled) + repeat('.', BAR - filled) + "]  " + text);
    }

    @Override
    public void ended(final String title, final List<String> rows) {
        close();
        out.accept(top(title));
        rows.forEach(this::row);
        out.accept(bottom());
    }

    private void close() {
        if (open) {
            out.accept(bottom());
            open = false;
        }
    }

    // The line's text broken at spaces into pieces that fit the box, each after the first indented, and a word too long
    // for the box cut where it must be
    static List<String> wrapped(final String line) {
        final List<String> pieces = new ArrayList<>();
        String rest = line;
        while (rest.length() > WIDTH - 4) {
            final int space = rest.lastIndexOf(' ', WIDTH - 4);
            final int cut = space > INDENT ? space : WIDTH - 4;
            pieces.add(rest.substring(0, cut));
            rest = "  " + rest.substring(cut).trim();
        }
        pieces.add(rest);
        return pieces;
    }

    private static String top(final String title) {
        final String start = "+- " + title + " ";
        return start + repeat('-', WIDTH - start.length() - 1) + "+";
    }

    private static String bottom() {
        return "+" + repeat('-', WIDTH - 2) + "+";
    }

    private static String padded(final String text) {
        return padded(text, WIDTH - 4);
    }

    private static String padded(final String text, final int width) {
        return text.length() >= width ? text : text + repeat(' ', width - text.length());
    }

    private static String repeat(final char mark, final int times) {
        final StringBuilder marks = new StringBuilder();
        for (int each = 0; each < times; each++) {
            marks.append(mark);
        }
        return marks.toString();
    }
}
