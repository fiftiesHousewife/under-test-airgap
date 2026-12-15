package io.github.fiftieshousewife.airgap.localstart.console;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The loop's progress as it goes: airgap's banner before the first start, a ruled heading for each start, what
 * happened in it indented below, a bar for each measure with its share done, then how the loop ended, in a box.
 * Plain ASCII, printed once, line by line, so a CI log keeps it as it is.
 */
public final class Steps implements Progress {

    private static final int BAR_MARKS = 30;
    private static final int RULE = 72;
    private static final int BOX = 96;
    private static final String INDENT = "  ";

    private final Consumer<String> out;
    private boolean begun;

    /** @param out where each line goes, such as the build's log */
    public Steps(final Consumer<String> out) {
        this.out = out;
    }

    @Override
    public void began(final int start) {
        line(ruled("-- launch " + start + " "));
    }

    @Override
    public void row(final String text) {
        Arrays.stream(text.split("\n")).forEach(each -> line(INDENT + each));
    }

    @Override
    public void bar(final String label, final double share, final String text) {
        final double done = Math.max(0, Math.min(1, share));
        final int filled = (int) Math.round(BAR_MARKS * done);
        row(String.format(Locale.ROOT, "%-8s [%s%s] %3d%%  %s", label, repeat('#', filled),
                repeat('.', BAR_MARKS - filled), Math.round(done * 100), text));
    }

    @Override
    public void ended(final String title, final List<String> rows) {
        final String[] first = rows.isEmpty() ? new String[] {title} : rows.get(0).split("\n", 2);
        final List<String> boxed = wrapped(first[0]);
        final int width = BOX;
        final String edge = "+" + repeat('-', width + 2) + "+";
        line("");
        line(edge);
        boxed.forEach(each -> line("| " + each + repeat(' ', width - each.length()) + " |"));
        line(edge);
        if (first.length > 1) {
            row(first[1]);
        }
        if (!rows.isEmpty()) {
            rows.subList(1, rows.size()).forEach(this::row);
        }
    }

    // The text in lines no longer than the box allows, broken at spaces, and a word longer than the box inside it
    static List<String> wrapped(final String text) {
        final List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (final String word : pieces(text)) {
            if (line.length() > 0 && line.length() + 1 + word.length() > BOX) {
                lines.add(line.toString());
                line = new StringBuilder();
            }
            line.append(line.length() > 0 ? " " : "").append(word);
        }
        lines.add(line.toString());
        return lines;
    }

    // The text's words, each longer than the box cut into pieces that fit it
    private static List<String> pieces(final String text) {
        final List<String> pieces = new ArrayList<>();
        for (final String word : text.split(" ")) {
            for (int at = 0; at < word.length() || at == 0; at += BOX) {
                pieces.add(word.substring(at, Math.min(word.length(), at + BOX)));
            }
        }
        return pieces;
    }

    // Each line, after the banner on the first
    private void line(final String text) {
        if (!begun) {
            Banner.LINES.forEach(out);
            begun = true;
        }
        out.accept(text);
    }

    private static String ruled(final String heading) {
        return heading + repeat('-', Math.max(4, RULE - heading.length()));
    }

    private static String repeat(final char mark, final int times) {
        final StringBuilder marks = new StringBuilder();
        for (int i = 0; i < times; i++) {
            marks.append(mark);
        }
        return marks.toString();
    }
}
