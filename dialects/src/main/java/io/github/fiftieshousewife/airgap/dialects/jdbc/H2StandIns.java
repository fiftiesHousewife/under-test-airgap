package io.github.fiftieshousewife.airgap.dialects.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.Outcomes;
import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;

/**
 * Connections to H2 standing in for a database, in its dialect: H2's own driver, from the application's class
 * loader, at the dialect's URL for the database asked for; the dialect's pack run once on each new stand-in database;
 * and the connection the application gets passing each statement through the dialect's rules, with jOOQ translating
 * them first where asked.
 */
@SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "A dialect's rules, read once and never changed")
public final class H2StandIns {

    private static final Set<String> PACKED = new HashSet<>();

    private final ClassLoader loader;
    private final Dialect dialect;
    private Outcomes outcomes = Outcomes.NONE;
    private StatementListener listener = StatementListener.NONE;
    private DriverName driver = DriverName.NONE;

    /**
     * @param loader the application's class loader, which has H2 (and jOOQ, if translating)
     * @param dialect the dialect's rules
     */
    public H2StandIns(final ClassLoader loader, final Dialect dialect) {
        this.loader = loader;
        this.dialect = dialect;
    }

    /**
     * @param told told what the rules do to each statement they change or skip, on every connection made after
     * @return these stand-ins, telling it
     */
    public H2StandIns recordingTo(final Outcomes told) {
        this.outcomes = told;
        return this;
    }

    /**
     * @param told told each statement as the application sent it, on every connection made after
     * @return these stand-ins, telling it
     */
    public H2StandIns listeningTo(final StatementListener told) {
        this.listener = told;
        return this;
    }

    /**
     * @param replaced the driver or data source the stand-in takes the place of, whose name and version the
     *     connection's metadata gives, if drivers.properties names it
     * @return these stand-ins, named so
     */
    public H2StandIns asDriver(final Object replaced) {
        this.driver = DriverName.of(replaced);
        return this;
    }

    /**
     * @param database the database the application's URL asked for
     * @param info the user, password and other properties the application gave
     * @return the stand-in connection
     * @throws Exception what H2 throws, as a driver would
     */
    public Object connect(final String database, final Properties info) throws Exception {
        final String url = dialect.urlFor(database);
        final Class<?> h2 = Class.forName("org.h2.Driver", true, loader);
        final Object connection = Calls.called(h2.getMethod("connect", String.class, Properties.class),
                h2.getMethod("load").invoke(null), new Object[] {url, info});
        packOnce(url, connection, dialect);
        StartedCopies.opened(url, loader, info);
        final Object translated = dialect.getTranslating() == null ? connection
                : Translating.from(dialect.getTranslating(), connection, loader);
        return new StandInConnection(loader, dialect, new Statements(dialect, connection).recordingTo(outcomes))
                .listeningTo(listener).drivenBy(driver).of(translated);
    }

    private static void packOnce(final String url, final Object connection, final Dialect dialect) throws Exception {
        synchronized (PACKED) {
            if (!PACKED.add(url)) {
                return;
            }
            final Object statement = Calls.call(connection, "createStatement");
            for (final String sql : dialect.getPack()) {
                Calls.call(statement, "execute", sql);
            }
        }
    }
}
