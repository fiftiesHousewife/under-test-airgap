package io.github.fiftieshousewife.airgap.localstart.console;

import java.util.List;

/**
 * What the local-start loop tells as it goes, for the console to show: a start beginning, a line of what happened in
 * it, a measure of how far something has got, and how the loop ended. Each is told once, as it happens.
 */
public interface Progress {

    Progress NONE = new Progress() {
    };

    /** @param start a start beginning, from 1 */
    default void began(final int start) {
    }

    /** @param text what the loop is doing now, shown in place until the next, never kept in the log */
    default void now(final String text) {
    }

    /** @param text what happened, in a line */
    default void row(final String text) {
    }

    /**
     * @param label what is measured, such as explore
     * @param share how much of the most there may be is done, from 0 to 1
     * @param text what it has found so far
     */
    default void bar(final String label, final double share, final String text) {
    }

    /**
     * @param title how the loop ended, such as finished or stopped
     * @param rows why, and what was written, a line each
     */
    default void ended(final String title, final List<String> rows) {
    }
}
