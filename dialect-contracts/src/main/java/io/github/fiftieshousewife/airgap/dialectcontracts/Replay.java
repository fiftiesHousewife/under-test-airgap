package io.github.fiftieshousewife.airgap.dialectcontracts;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.jdbc.H2StandIns;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A corpus replayed into a database, which stays open to be read: into H2 standing in for its database through the
 * dialect flipper, the built-in rules and the corpus's own, with a ledger of what the rules did; or into a real
 * Postgres, as it is.
 */
public final class Replay implements AutoCloseable {

    private static final AtomicInteger DATABASES = new AtomicInteger();

    private final Connection connection;
    private final List<String> ledgerLines;

    private Replay(final Connection connection, final List<String> ledger) {
        this.connection = connection;
        this.ledgerLines = List.copyOf(ledger);
    }

    /**
     * @param corpus the migrations
     * @return them replayed into a new H2 stand-in for the database they are written for
     * @throws Exception what the stand-in or the migration tool throws
     */
    public static Replay intoH2(final Corpus corpus) throws Exception {
        final Ledger ledger = new Ledger();
        final Connection connection = (Connection) new H2StandIns(Replay.class.getClassLoader(),
                Dialect.named(corpus.getDialect(), corpus.getRules())).recordingTo(ledger)
                .connect(corpus.getName() + "_" + DATABASES.incrementAndGet(), new Properties());
        return replayed(corpus, connection, ledger);
    }

    /**
     * @param corpus the migrations
     * @param connection a new, empty database, which the replay closes
     * @return them replayed into it
     * @throws Exception what the database or the migration tool throws
     */
    public static Replay into(final Corpus corpus, final Connection connection) throws Exception {
        return replayed(corpus, connection, new Ledger());
    }

    private static Replay replayed(final Corpus corpus, final Connection connection, final Ledger ledger)
            throws Exception {
        try {
            return new Replay(connection, ledger.lines(corpus.replay(connection, ledger)));
        } catch (Exception failed) {
            connection.close();
            throw failed;
        }
    }

    /** @return each change, how it ran, and what the rules did to its statements */
    public List<String> ledger() {
        return ledgerLines;
    }

    /**
     * @return what the migrations left, a line each
     * @throws SQLException if the database can't be read
     */
    public List<String> snapshot() throws SQLException {
        return Snapshot.of(connection);
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
