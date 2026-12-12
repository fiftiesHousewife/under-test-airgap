package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import io.github.fiftieshousewife.airgap.localstart.explore.record.BoundValue;
import io.github.fiftieshousewife.airgap.localstart.explore.record.Ran;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.StatementReader;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The tables a try's INSERTs wrote to: the table it made a row in, of the INSERTs that ran, and the table it reached,
// of those too that failed, such as on a unique key. Each is the table of the INSERT that bound the most of the values
// the try sent, the first of those that bound as many, or of the last INSERT if none bound any (see TryReading). An
// INSERT that inserted no row counts for neither
final class MadeIn {

    private final Collection<String> sent;
    private final Most rowMade = new Most();
    private final Most anyInsert = new Most();

    MadeIn(final Collection<String> sent) {
        this.sent = sent;
    }

    void read(final Ran ran) {
        final ReadStatement read = StatementReader.read(ran.getSql());
        if (!isInsert(read) || Integer.valueOf(0).equals(ran.getUpdated())) {
            return;
        }
        final String table = LookupConditions.plain(read.getTables().get(0));
        final long bound = ran.getBound().stream().map(BoundValue::getText).filter(sent::contains).distinct().count();
        anyInsert.see(table, bound);
        if (ran.isChanging()) {
            rowMade.see(table, bound);
        }
    }

    static boolean isInsert(final ReadStatement read) {
        return "insert".equals(read.getKind()) && !read.getTables().isEmpty();
    }

    // Each column an INSERT that failed so wrote, with the value it bound there, by the table's and column's names
    static Map<List<String>, String> failedInsert(final Ran ran, final boolean failedSo) {
        final ReadStatement read = StatementReader.read(ran.getSql());
        final Map<List<String>, String> written = new LinkedHashMap<>();
        if (failedSo && isInsert(read)) {
            final Map<Integer, String> bound = TryReading.bound(ran);
            read.getComparisons().forEach(each -> Optional.ofNullable(bound.get(each.getPlaceholder() + 1))
                    .ifPresent(value -> written.put(TryReading.pair(read.getTables().get(0),
                            each.getColumn().getColumn()), value)));
        }
        return written;
    }

    String table() {
        return rowMade.table();
    }

    String reached() {
        return anyInsert.table();
    }

    private static final class Most {

        private String most;
        private long bound;
        private String latest;

        void see(final String table, final long count) {
            latest = table;
            if (count > bound) {
                most = table;
                bound = count;
            }
        }

        String table() {
            return most == null ? latest : most;
        }
    }
}
