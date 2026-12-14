package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.record.BoundValue;
import io.github.fiftieshousewife.airgap.localstart.explore.record.Got;
import io.github.fiftieshousewife.airgap.localstart.explore.record.Ran;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.StatementReader;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// The tables a try's INSERTs wrote to: the table it made a row in, of the INSERTs that ran, and the table it reached,
// of those too that failed, such as on a unique key. Each is the table of the INSERT that bound the most of the values
// the try sent, the first of those that bound as many (see TryReading). None if none bound any: an application may
// write a record of the request before the row and a notification after it. An INSERT that inserted no row counts for
// neither. A row the try's INSERT made is its own, and not among the rows it read
final class MadeIn {

    private final Collection<String> sent;
    private final Most rowMade = new Most();
    private final Most anyInsert = new Most();
    private final Set<List<String>> ownKeys = new HashSet<>();
    private final OwnRows own = new OwnRows();

    MadeIn(final Collection<String> sent) {
        this.sent = sent;
    }

    void read(final Ran ran) {
        own.updated(ran);
        final ReadStatement read = StatementReader.read(ran.getSql());
        if (!isInsert(read) || Integer.valueOf(0).equals(ran.getUpdated())) {
            return;
        }
        final String table = LookupConditions.plain(read.getTables().get(0));
        final long bound = ran.getBound().stream().map(BoundValue::getText).filter(sent::contains).distinct().count();
        anyInsert.see(table, bound);
        if (ran.isChanging()) {
            rowMade.see(table, bound);
            own.inserted(insertedIf(ran, true));
        }
    }

    // The rows a query found that the try didn't make itself: a row read back by the key its own INSERT generated, or
    // holding the values it bound (see OwnRows), is no row the try needed, and a command sent to it moves only the
    // try's own row
    List<Lookup> others(final Ran ran, final Got got, final List<Lookup> lookups) {
        final ReadStatement read = StatementReader.read(ran.getSql());
        if (got.isGeneratedKeys() && isInsert(read)) {
            got.getValues().forEach(key -> ownKeys.add(TryReading.pair(read.getTables().get(0), key.getText())));
        }
        final Set<String> ownTables = own.tablesOf(got);
        return lookups.stream().filter(Lookup::isFound)
                .filter(lookup -> !ownTables.contains(LookupConditions.plain(lookup.getTable())))
                .filter(lookup -> !ownKeys.contains(TryReading.pair(lookup.getTable(), lookup.getValue())))
                .collect(Collectors.toList());
    }

    static boolean isInsert(final ReadStatement read) {
        return "insert".equals(read.getKind()) && !read.getTables().isEmpty();
    }

    // Each column an INSERT wrote, if the condition holds, with the value it bound there, by the table's and
    // column's names
    static Map<List<String>, String> insertedIf(final Ran ran, final boolean holds) {
        final ReadStatement read = StatementReader.read(ran.getSql());
        final Map<List<String>, String> written = new LinkedHashMap<>();
        if (holds && isInsert(read)) {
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

        void see(final String table, final long count) {
            if (count > bound) {
                most = table;
                bound = count;
            }
        }

        String table() {
            return most;
        }
    }
}
