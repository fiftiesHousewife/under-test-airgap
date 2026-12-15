package io.github.fiftieshousewife.airgap.dialects.jdbc;

import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import io.github.fiftieshousewife.airgap.dialects.recorded.Execution;
import io.github.fiftieshousewife.airgap.dialects.recorded.ResultRead;
import java.util.ArrayList;
import java.util.List;

// A listener that keeps each run and each result it is told, but a CREATE's, if it records values
final class RecordingListener implements StatementListener {

    final List<Execution> executions = new ArrayList<>();
    final List<ResultRead> reads = new ArrayList<>();
    private final boolean records;

    RecordingListener(final boolean records) {
        this.records = records;
    }

    @Override
    public int started(final String dialect, final String sql, final String how) {
        return 0;
    }

    @Override
    public void ended(final int entered, final int errorCode) {
        // Only values are kept.
    }

    @Override
    public boolean recordsValues() {
        return records;
    }

    @Override
    public void executed(final String dialect, final Execution execution) {
        if (!execution.getSql().startsWith("CREATE")) {
            executions.add(execution);
        }
    }

    @Override
    public void read(final String dialect, final ResultRead read) {
        reads.add(read);
    }
}
