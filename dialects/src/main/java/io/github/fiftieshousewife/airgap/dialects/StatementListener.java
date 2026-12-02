package io.github.fiftieshousewife.airgap.dialects;

/**
 * Told each statement as the application sent it to a stand-in, before the rules rewrite it, and how it ended: for
 * recording the SQL an application sends. What it is told while a statement runs (the stand-in's own work, H2's
 * driver beneath) comes between {@link #started} and {@link #ended}, so it can tell the outermost statement from
 * what that one caused. {@code NONE} is told nothing: what a stand-in tells when nobody asked.
 */
public interface StatementListener {

    StatementListener NONE = new StatementListener() {
        @Override
        public int started(final String dialect, final String sql, final String how) {
            return 0;
        }

        @Override
        public void ended(final int entered, final int errorCode) {
            // Nobody to tell.
        }
    };

    /**
     * @param dialect the dialect the stand-in stands in for
     * @param sql the statement as the application sent it
     * @param how the method it was sent by: {@code prepareStatement}, {@code execute} and the like
     * @return what to give {@link #ended} when the statement has run
     */
    int started(String dialect, String sql, String how);

    /**
     * @param entered what {@link #started} gave
     * @param errorCode the error the stand-in rejected the statement with, or 0 if it ran
     */
    void ended(int entered, int errorCode);
}
