package io.github.fiftieshousewife.airgap.localstart.console;

import java.util.List;

/** Numbers each start on from the last, when a new attempt of the loop numbers its own from 1 again. */
public final class CarriedOnNumbers implements Progress {

    private final Progress shown;
    private int before;
    private int last;

    /** @param shown where the progress goes, with the starts numbered on */
    public CarriedOnNumbers(final Progress shown) {
        this.shown = shown;
    }

    @Override
    public void began(final int start) {
        if (start == 1 && last > 0) {
            before = last;
        }
        last = before + start;
        shown.began(last);
    }

    @Override
    public void now(final String text) {
        shown.now(text);
    }

    @Override
    public void row(final String text) {
        shown.row(text);
    }

    @Override
    public void bar(final String label, final double share, final String text) {
        shown.bar(label, share, text);
    }

    @Override
    public void ended(final String title, final List<String> rows) {
        shown.ended(title, rows);
    }
}
