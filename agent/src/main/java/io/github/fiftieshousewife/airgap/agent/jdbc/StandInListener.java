package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.dialects.Placeholder;
import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import java.util.concurrent.Callable;

// What a stand-in database tells the SQL record (see SqlRecord): each statement the application sent it, how it ended,
// a prepared statement failing when run, and a stub's placeholder bound. The stand-in's own work, such as writing out
// a table's data, is the agent's own: never recorded, and never checked.
final class StandInListener implements StatementListener {

    @Override
    public int started(final String dialect, final String sql, final String how) {
        return SqlRecord.started(dialect, sql, how);
    }

    @Override
    public void ended(final int entered, final int errorCode) {
        SqlRecord.ended(entered, errorCode);
    }

    @Override
    public void failed(final String dialect, final String sql, final int errorCode) {
        SqlRecord.failed(dialect, sql, errorCode);
    }

    @Override
    public void bound(final String dialect, final Placeholder placeholder) {
        SqlRecord.noted(dialect, placeholder.getSql(), into -> into.bound(into.sent(dialect, placeholder.getSql(),
                "prepareCall"), placeholder.getPosition(), placeholder.getSetter()));
    }

    @Override
    public <T> T unrecorded(final Callable<T> work) throws Exception {
        return SqlRecord.givenByOwnWork(work);
    }
}
