package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.sql.SQLException;

/**
 * A query of the stand-in database that failed while looking for a row a lookup needs, kept apart from a query that
 * found none, which makes a row with SQL. The create asking ends, with the cause, and the next create runs.
 */
public final class RowsUnread extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** @param cause why the query failed */
    public RowsUnread(final SQLException cause) {
        super(cause.getMessage(), cause);
    }
}
