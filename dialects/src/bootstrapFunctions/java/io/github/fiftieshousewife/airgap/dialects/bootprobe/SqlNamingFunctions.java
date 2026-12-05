package io.github.fiftieshousewife.airgap.dialects.bootprobe;

import java.sql.Connection;
import java.sql.SQLException;

/** A pack function's class one of whose methods names a java.sql type, as Postgres's setval does. */
public final class SqlNamingFunctions {

    private SqlNamingFunctions() {
    }

    /** @param text some text @return it twice */
    public static String twice(final String text) {
        return text + text;
    }

    /** @param connection a connection @return whether it is closed @throws SQLException if it can't say */
    public static boolean closed(final Connection connection) throws SQLException {
        return connection.isClosed();
    }
}
