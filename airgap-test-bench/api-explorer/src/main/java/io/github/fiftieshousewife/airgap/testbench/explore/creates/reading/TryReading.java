package io.github.fiftieshousewife.airgap.testbench.explore.creates.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.testbench.explore.record.Got;
import io.github.fiftieshousewife.airgap.testbench.explore.record.Ran;
import io.github.fiftieshousewife.airgap.testbench.explore.record.RecordReader;
import io.github.fiftieshousewife.airgap.testbench.explore.record.RecordReader.Recorded;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.Lookups;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.RowConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.Table;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reads what one try's SQL showed: each query that compared a marker the try sent with a column, the lookup, whether
 * it found a row and whether a unique key holds the column; the table the try made a row in (see MadeIn); a missing
 * parent row (see MissingParents). One reading reads the record's lines before the first try, then each try's in turn.
 */
public final class TryReading {

    private final RecordReader reader = new RecordReader();
    private final Set<List<String>> referred = new HashSet<>();
    private final Clashes clashes;
    private final TooLong tooLong;
    private final MissingParents parents;
    private final WrittenColumns written;
    private final Lookups conditions;
    private final JoinTables joins;
    private String user;

    /**
     * @param tables the stand-in schema's tables, so a lookup by a column a foreign key refers to is a reference, and
     *     a value an INSERT that broke a unique key wrote to a unique column is a clash, and a column a lookup over
     *     several tables writes without its table has the table that holds it (see Lookups)
     */
    public TryReading(final Collection<Table> tables) {
        clashes = new Clashes(tables);
        tooLong = new TooLong(tables);
        parents = new MissingParents(tables);
        written = new WrittenColumns(tables);
        conditions = new Lookups(tables);
        joins = new JoinTables(tables);
        tables.stream().flatMap(table -> table.getKeys().stream())
                .forEach(key -> referred.add(pair(key.getRefersTo(), key.getReferredColumn())));
    }

    /** @param name the user the explorer is logged in as, which a try's SQL may look up @return this reading */
    public TryReading loggedInAs(final String name) {
        user = name;
        return this;
    }

    /** @param line a line of the record before a try, read only for the text of a statement it records */
    public void readBefore(final String line) {
        reader.readStatement(line);
    }

    /**
     * @param sent the try's status, text and the record lines it caused
     * @param markers the markers it sent
     * @return what it showed
     */
    public TryOutcome of(final TrySent sent, final Collection<String> markers) {
        final TryOutcome.TryOutcomeBuilder outcome = started(sent);
        final Map<String, Ran> last = new HashMap<>();
        final MadeIn made = new MadeIn(markers);
        final Map<String, Integer> cut = new LinkedHashMap<>();
        for (final Recorded each : reader.read(sent.getLines())) {
            if (each instanceof Ran) {
                last.put(each.getThread() + each.getSql(), (Ran) each);
                made.read((Ran) each);
                cut.putAll(ran(outcome, (Ran) each, markers));
            } else {
                Optional.ofNullable(last.get(each.getThread() + each.getSql())).ifPresent(ran -> {
                    final List<Lookup> all = lookups(ran, (Got) each, MadeIn.bound(ran).values());
                    outcome.lookups(lookups(ran, (Got) each, markers)).misses(missed(all))
                            .reads(made.others(ran, (Got) each, all)).joinReads(joins.of(all, (Got) each));
                });
            }
        }
        return outcome.tooLong(cut).madeIn(made.table()).reached(made.reached()).build();
    }

    // What a statement showed of the markers: those that broke a unique key, named no parent row or were out of their
    // column's range, what the schema holds on each column written (WrittenColumns), and those too long for theirs
    private Map<String, Integer> ran(final TryOutcome.TryOutcomeBuilder outcome, final Ran ran,
            final Collection<String> markers) {
        outcome.clashes(clashes.of(ran, markers)).lookups(parents.of(ran, markers)).nullColumns(written.nulls(ran))
                .columnConstraints(written.constraints(ran).entrySet())
                .overflows(TooLong.outOfRange(ran, markers)).overflows(tooLong.numbers(ran, markers));
        return tooLong.of(ran, markers);
    }

    /**
     * @param sent a try that made a row, though none of its INSERTs bound a value it traced, as a body of ids alone
     * @param values every value its body sent
     * @return the table of the INSERT that bound two or more of them (one, such as a 1, may be any id); else the table
     *     whose INSERT generated a key the response returns (see ReturnedKey)
     */
    public Optional<String> madeBy(final TrySent sent, final Collection<String> values) {
        final MadeIn made = new MadeIn(values);
        final List<Recorded> recorded = reader.read(sent.getLines());
        recorded.stream().filter(Ran.class::isInstance).forEach(each -> made.read((Ran) each));
        return made.boundTwice().map(Optional::of).orElseGet(() -> ReturnedKey.of(recorded, sent.getText(), values));
    }

    private static TryOutcome.TryOutcomeBuilder started(final TrySent sent) {
        return TryOutcome.builder().status(sent.getStatus()).text(sent.getText()).thrown(sent.getThrown())
                .fault(sent.getFault());
    }

    // Each reference by any value bound that found no row, as a row a try was sent may fail a stricter lookup
    private static List<Lookup> missed(final List<Lookup> all) {
        return all.stream().filter(lookup -> !lookup.isFound() && lookup.isReferred()).collect(Collectors.toList());
    }

    private List<Lookup> lookups(final Ran ran, final Got got, final Collection<String> markers) {
        final Map<Integer, String> bound = MadeIn.bound(ran);
        final List<Lookup> lookups = new ArrayList<>();
        bound.values().stream().filter(value -> markers.contains(value) || value.equals(user)).distinct()
                .forEach(marker -> conditions.of(ran.getSql(), bound, marker)
                        .ifPresent(conditions -> lookups.add(lookup(conditions, marker, got).toBuilder()
                                .place(MadeIn.placeOf(ran, marker)).build())));
        return got.isGeneratedKeys() ? Collections.<Lookup>emptyList() : lookups;
    }

    private Lookup lookup(final RowConditions conditions, final String marker, final Got got) {
        final List<String> by = pair(conditions.getTable(), conditions.getLookedUpBy());
        return Lookup.builder().table(conditions.getTable()).column(conditions.getLookedUpBy()).value(marker)
                .found(!got.isEmpty()).user(marker.equals(user)).referred(referred.contains(by))
                .unique(clashes.isUnique(by)).conditions(conditions).build();
    }

    static List<String> pair(final String table, final String column) {
        return Arrays.asList(LookupConditions.plain(table), LookupConditions.plain(column));
    }
}
