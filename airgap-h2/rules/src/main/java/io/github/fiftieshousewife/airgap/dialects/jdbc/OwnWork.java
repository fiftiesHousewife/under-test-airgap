package io.github.fiftieshousewife.airgap.dialects.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import io.github.fiftieshousewife.airgap.dialects.data.DataFolder;
import io.github.fiftieshousewife.airgap.dialects.data.ForeignKeys;
import io.github.fiftieshousewife.airgap.dialects.data.SchemaChanges;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

// What the stand-in reads from a database as its own work, unrecorded, while it keeps the data: the foreign keys, and
// H2's script of the schema
final class OwnWork {

    private OwnWork() {
    }

    // A database's foreign keys; none if they can't be read
    static Map<String, Set<String>> keysOf(final String database, final StatementListener listener) {
        final Map<String, Set<String>> keys = ownWorkOn(database, listener, ForeignKeys::readFrom);
        return keys == null ? new HashMap<>() : keys;
    }

    // The change to the schema an earlier statement made, kept, and the state of the schema met by one that may change
    // it (see SchemaChanges); a change that can't be kept is left out, and the tests replay none of its database's
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The data folder, and a database's name")
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // JDBC by reflection declares Exception
    static void schemaChanged(final String sql, final ListenedCall call, final File log) {
        final String name = Opened.nameOf(call.getDatabase());
        try {
            DataFolder.logged(SchemaChanges.ran(sql, new File(DataFolder.beside(log), name),
                    () -> ownWorkOn(name, call.getListener(), SchemaChanges::scriptOf)), log);
        } catch (Exception unkept) {
            SchemaChanges.forgotten();
        }
    }

    // Work on one database as the stand-in's own, unrecorded; null if it fails
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // JDBC by reflection declares Exception
    private static <T> T ownWorkOn(final String database, final StatementListener listener, final Opened.Work<T> work) {
        final Kept<T> kept = new Kept<>(work);
        try {
            listener.unrecorded(() -> {
                StartedCopies.onEach(each -> each.equals(database) ? kept : ignoredLookups -> null);
                return null;
            });
        } catch (Exception failed) {
            return null;
        }
        return kept.answer;
    }

    // Work whose answer is kept
    private static final class Kept<T> implements Opened.Work<T> {

        private final Opened.Work<T> work;
        private T answer;

        Kept(final Opened.Work<T> work) {
            this.work = work;
        }

        @Override
        public T on(final Lookups database) throws Exception {
            answer = work.on(database);
            return answer;
        }
    }
}
