package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import io.github.fiftieshousewife.airgap.agent.Settings;
import io.github.fiftieshousewife.airgap.dialects.Placeholder;
import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Records the SQL an application sends (see {@link SqlFile}), from the advice on every JDBC connection and statement
 * and from the stand-ins' listener. Only the outermost statement on a thread is recorded, so a statement through a
 * pool's wrapper, or the stand-in's rewritten statement in H2 beneath it, is recorded once, as the application sent
 * it; a class from no driver is passed over, for the driver's beneath it to record. The agent's own work is never
 * recorded. Its {@code LISTENER} is told each statement a stand-in is sent, in the dialect it stands in for. Written
 * to {@code <report>-sql.jsonl}, in a local start always and in test runs with {@code sql: record}.
 * Loaded by the bootstrap class loader, like {@link Gate}.
 */
public final class SqlRecord {

    public static final StatementListener LISTENER = new StatementListener() {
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
            noted(dialect, placeholder.getSql(), into -> into.bound(into.sent(dialect, placeholder.getSql(),
                    "prepareCall"), placeholder.getPosition(), placeholder.getSetter()));
        }
    };

    private static final OwnWork OWN_WORK = Gate.ownWork();
    private static final int PASSED = 0;
    private static final int NESTED = 1;
    private static final int OUTERMOST = 2;
    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);
    private static final ThreadLocal<String[]> SHAPE = ThreadLocal.withInitial(() -> new String[1]);
    private static volatile SqlFile file;

    private SqlRecord() {
    }

    /** @param settings the agent's settings: whether to record, the report beside which, the project's packages */
    public static void open(final Settings settings) {
        final Path report = settings.getReport();
        final Path name = report.getFileName();
        file = settings.recordsSql() && name != null ? new SqlFile(report.resolveSibling(
                withoutEnding(name.toString()) + "-sql.jsonl").toFile(), settings.getRun(),
                settings.getProject()) : null;
    }

    /**
     * A connection or statement is being sent SQL.
     *
     * @param sender the connection or statement, whose class names the driver and so the dialect
     * @param sql the SQL text, as the application wrote it
     * @param how the name of the JDBC method sending it
     * @return what to give {@link #left}
     */
    public static int entering(final Object sender, final String sql, final String how) {
        return file == null ? PASSED : started(SqlDialects.of(sender.getClass().getName()), sql, how);
    }

    /**
     * @param entered what {@link #entering} gave
     * @param thrown what the method threw, or null
     * @param returned what it returned: a prepared statement or a result set, noted against the statement's shape
     */
    public static void left(final int entered, final Throwable thrown, final Object returned) {
        if (entered != PASSED && thrown == null) {
            SqlResults.came(returned, SHAPE.get()[0]);
        }
        ended(entered, thrown == null ? 0 : SqlErrors.codeOf(thrown));
    }

    // The record being written, or null when nothing is recorded
    static SqlFile recording() {
        return file;
    }

    static int started(final String dialect, final String sql, final String how) {
        final SqlFile into = file;
        if (into == null || isPassedOver(dialect, sql)) {
            return PASSED;
        }
        if (++DEPTH.get()[0] > 1) {
            return NESTED;
        }
        asOwnWork(() -> SHAPE.get()[0] = into.sent(dialect, sql, how));
        return OUTERMOST;
    }

    private static boolean isPassedOver(final String dialect, final String sql) {
        return dialect == null || sql == null || Gate.isDeciding();
    }

    static void ended(final int entered, final int errorCode) {
        if (entered == PASSED) {
            return;
        }
        DEPTH.get()[0]--;
        final SqlFile into = file;
        if (entered == OUTERMOST && errorCode != 0 && into != null) {
            asOwnWork(() -> into.rejected(SHAPE.get()[0], errorCode, "rejected"));
        }
    }

    // A statement prepared earlier, recorded then, failed when it was run: noted against its shape
    static void failed(final String dialect, final String sql, final int errorCode) {
        if (errorCode != 0) {
            noted(dialect, sql, into -> into.rejected(into.sent(dialect, sql, "prepareStatement"), errorCode,
                    "failed"));
        }
    }

    // A note against a statement recorded earlier, written as the agent's own work
    private static void noted(final String dialect, final String sql, final Consumer<SqlFile> note) {
        final SqlFile into = file;
        if (into != null && !isPassedOver(dialect, sql)) {
            asOwnWork(() -> note.accept(into));
        }
    }

    private static void asOwnWork(final Runnable work) {
        OWN_WORK.starts();
        try {
            work.run();
        } finally {
            OWN_WORK.ends();
        }
    }

    private static String withoutEnding(final String name) {
        return name.endsWith(".jsonl") ? name.substring(0, name.length() - ".jsonl".length()) : name;
    }
}
