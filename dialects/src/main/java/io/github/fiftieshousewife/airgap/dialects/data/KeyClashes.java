package io.github.fiftieshousewife.airgap.dialects.data;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.sql.SQLException;

// A table's rows replaced again when the replacement clashes on a unique key: the application's background work, such
// as an event handler's after an earlier request, can insert a row between the delete and the insert, as H2 lets a new
// key in beside another transaction's delete, and the next delete removes that row
final class KeyClashes {

    static final int MOST_TRIES = 3;
    private static final String UNIQUE_KEY = "23505";

    private KeyClashes() {
    }

    @SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
            justification = "Database throws what H2 throws, as it is")
    interface Replacement {
        void run() throws Exception;
    }

    static void retried(final Replacement replacement) throws Exception {
        retried(replacement, 1);
    }

    private static void retried(final Replacement replacement, final int tries) throws Exception {
        try {
            replacement.run();
        } catch (final SQLException | ReflectiveOperationException thrown) {
            if (tries >= MOST_TRIES || !isKeyClash(thrown)) {
                throw thrown;
            }
            retried(replacement, tries + 1);
        }
    }

    static boolean isKeyClash(final Throwable thrown) {
        for (Throwable each = thrown; each != null; each = each.getCause()) {
            if (each instanceof SQLException && UNIQUE_KEY.equals(((SQLException) each).getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
