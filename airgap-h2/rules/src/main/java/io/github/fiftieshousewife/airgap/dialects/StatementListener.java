package io.github.fiftieshousewife.airgap.dialects;

import io.github.fiftieshousewife.airgap.dialects.recorded.Execution;
import io.github.fiftieshousewife.airgap.dialects.recorded.ResultRead;
import java.util.concurrent.Callable;

/**
 * Told each statement as the application sent it to a stand-in, before the rules rewrite it, and how it ended: for
 * recording the SQL an application sends. What it is told while a statement runs (the stand-in's own work, H2's
 * driver beneath) comes between {@link #started} and {@link #ended}, so it can tell the outermost statement from
 * what that one caused; a prepared statement that fails when run is told to {@link #failed}. {@code NONE} is told
 * nothing: what a stand-in tells when nobody asked.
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

    /**
     * A statement prepared earlier, and recorded then, failed when it was run: a value H2 couldn't take, a constraint.
     *
     * @param dialect the dialect the stand-in stands in for
     * @param sql the statement as the application prepared it
     * @param errorCode the error it failed with
     */
    default void failed(final String dialect, final String sql, final int errorCode) {
        // Told only to a listener that records failures.
    }

    /**
     * A placeholder of a call the stand-in answers itself was set, or registered as an out parameter.
     *
     * @param dialect the dialect the stand-in stands in for
     * @param placeholder the call, the placeholder's position and the method it was set by
     */
    default void bound(final String dialect, final Placeholder placeholder) {
        // Told only to a listener that records setters.
    }

    /**
     * @return whether it records the values the application binds and reads, as a local start's record does: only then
     *     is it told {@link #executed} and {@link #read}
     */
    default boolean recordsValues() {
        return false;
    }

    /**
     * A statement ran, told to a listener that records values.
     *
     * @param dialect the dialect the stand-in stands in for
     * @param execution its SQL as the application sent it, the values bound to it and the rows it changed
     */
    default void executed(final String dialect, final Execution execution) {
        // Told only to a listener that records values.
    }

    /**
     * A result was read to its end, or closed, told to a listener that records values.
     *
     * @param dialect the dialect the stand-in stands in for
     * @param read the SQL it came from, the rows the application moved to and the values it read
     */
    default void read(final String dialect, final ResultRead read) {
        // Told only to a listener that records values.
    }

    /**
     * Does the stand-in's own work that isn't the application's, such as writing out a table's data: unrecorded, and
     * unchecked by a listener that checks what the application does, or, by default, by the airgap agent if attached.
     *
     * @param <T> what the work gives
     * @return what the work gives
     * @throws Exception what it throws
     */
    default <T> T unrecorded(final Callable<T> work) throws Exception {
        return AgentsOwnWork.unrecorded(work);
    }
}
