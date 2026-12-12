package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.record.BoundValue;
import io.github.fiftieshousewife.airgap.localstart.explore.record.Got;
import io.github.fiftieshousewife.airgap.localstart.explore.record.Ran;
import io.github.fiftieshousewife.airgap.localstart.explore.record.RecordReader;
import io.github.fiftieshousewife.airgap.localstart.explore.record.RecordReader.Recorded;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.StatementReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Reads what one try's SQL showed: each query that compared a marker the try sent with a column, the lookup, and
 * whether it found a row; and the table the try made a row in, the table of the first INSERT that wrote a marker, or
 * of the last INSERT if none did, as an application that also records each command it serves inserts that row too.
 * The SQL record holds each statement's text once a run, so one reading reads the record's lines before the first try,
 * then each try's lines in turn.
 */
public final class TryReading {

    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?");

    private final RecordReader reader = new RecordReader();
    private final Set<List<String>> referred = new HashSet<>();
    private final Clashes clashes;

    /**
     * @param tables the stand-in schema's tables, so a lookup by a column a foreign key refers to is a reference, and
     *     a value an INSERT that broke a unique key wrote to a unique column is a clash
     */
    public TryReading(final Collection<Table> tables) {
        clashes = new Clashes(tables);
        for (final Table table : tables) {
            table.getKeys().forEach(key -> referred.add(pair(key.getRefersTo(), key.getReferredColumn())));
        }
    }

    /** @param lines the record's lines before the first try, for the text of the statements they record */
    public void readBefore(final String lines) {
        reader.read(lines);
    }

    /**
     * @param sent the try's status, text and the record lines it caused
     * @param markers the markers it sent
     * @return what it showed
     */
    public TryOutcome of(final TrySent sent, final Collection<String> markers) {
        final TryOutcome.TryOutcomeBuilder outcome = TryOutcome.builder().status(sent.getStatus())
.text(sent.getText()).thrown(sent.getThrown()).fault(sent.getFault());
        final Map<String, Ran> last = new HashMap<>();
        final Inserts inserts = new Inserts(markers);
        for (final Recorded each : reader.read(sent.getLines())) {
            if (each instanceof Ran) {
                last.put(each.getThread() + each.getSql(), (Ran) each);
                inserts.read((Ran) each);
                clashes.of((Ran) each, markers).forEach(outcome::clash);
                overflowing((Ran) each, markers).forEach(outcome::overflow);
            } else {
                Optional.ofNullable(last.get(each.getThread() + each.getSql()))
                        .ifPresent(ran -> outcome.lookups(lookups(ran, (Got) each, markers))
                                .reads(found(ran, (Got) each)));
            }
        }
        return outcome.madeIn(inserts.madeIn()).build();
    }

    // The traced numbers a statement bound that failed as a number was out of its column's range
    private static List<String> overflowing(final Ran ran, final Collection<String> traced) {
        return ran.isOutOfRange() ? bound(ran).values().stream().filter(traced::contains)
                .filter(value -> NUMBER.matcher(value).matches()).collect(Collectors.toList())
                : Collections.emptyList();
    }

    // Each row the query found, by any value bound
    private List<Lookup> found(final Ran ran, final Got got) {
        return lookups(ran, got, bound(ran).values()).stream().filter(Lookup::isFound).collect(Collectors.toList());
    }

    static Map<Integer, String> bound(final Ran ran) {
        final Map<Integer, String> bound = new HashMap<>();
        ran.getBound().stream().filter(each -> each.getText() != null).forEach(each -> bound.put(each.getPosition(),
                each.getText()));
        return bound;
    }

    private List<Lookup> lookups(final Ran ran, final Got got, final Collection<String> markers) {
        final Map<Integer, String> bound = bound(ran);
        final List<Lookup> lookups = new ArrayList<>();
        bound.values().stream().filter(markers::contains).distinct().forEach(marker -> LookupConditions.of(
                ran.getSql(), bound, marker).ifPresent(conditions -> lookups.add(lookup(conditions, marker, got))));
        return got.isGeneratedKeys() ? Collections.<Lookup>emptyList() : lookups;
    }

    private Lookup lookup(final RowConditions conditions, final String marker, final Got got) {
        return Lookup.builder().table(conditions.getTable()).column(conditions.getLookedUpBy()).value(marker)
                .found(!got.isEmpty()).referred(referred.contains(pair(conditions.getTable(),
                        conditions.getLookedUpBy()))).conditions(conditions).build();
    }

    static List<String> pair(final String table, final String column) {
        return Arrays.asList(LookupConditions.plain(table), LookupConditions.plain(column));
    }

    // The INSERTs a try ran: the table of the first that wrote a marker, else of the last
    static final class Inserts {

        private final Collection<String> markers;
        private String marked;
        private String latest;

        Inserts(final Collection<String> markers) {
            this.markers = markers;
        }

        void read(final Ran ran) {
            final ReadStatement read = StatementReader.read(ran.getSql());
            if (!isInsert(read) || !ran.isChanging()) {
                return;
            }
            latest = LookupConditions.plain(read.getTables().get(0));
            if (marked == null && ran.getBound().stream().map(BoundValue::getText).anyMatch(markers::contains)) {
                marked = latest;
            }
        }

        static boolean isInsert(final ReadStatement read) {
            return "insert".equals(read.getKind()) && !read.getTables().isEmpty();
        }

        String madeIn() {
            return marked == null ? latest : marked;
        }
    }
}
