package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.record.Got;
import io.github.fiftieshousewife.airgap.localstart.explore.record.Ran;
import io.github.fiftieshousewife.airgap.localstart.explore.record.RecordReader;
import io.github.fiftieshousewife.airgap.localstart.explore.record.RecordReader.Recorded;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.LookupConditions;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.Lookups;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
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
 * Reads what one try's SQL showed: each query that compared a marker the try sent with a column, the lookup, and
 * whether it found a row; and the table the try made a row in, the table of the INSERT that bound the most of the
 * values the try sent, the first of those that bound as many, and none if none bound any. A row an INSERT
 * named by a foreign key that wasn't there is a lookup that found nothing (see MissingParents). An application
 * that also records each command it serves inserts that row too, binding the body as one text and only a few values
 * on their own, such as an office's id.
 * The SQL record holds each statement's text once a run, so one reading reads the record's lines before the first try,
 * then each try's lines in turn.
 */
public final class TryReading {

    private final RecordReader reader = new RecordReader();
    private final Set<List<String>> referred = new HashSet<>();
    private final Clashes clashes;
    private final TooLong tooLong;
    private final MissingParents parents;
    private final Lookups conditions;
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
        conditions = new Lookups(tables);
        tables.stream().flatMap(table -> table.getKeys().stream())
                .forEach(key -> referred.add(pair(key.getRefersTo(), key.getReferredColumn())));
    }

    /**
     * @param name the name of the user the explorer's requests are logged in as, which a try's SQL may look up as a
     *     value it sent
     * @return this reading
     */
    public TryReading loggedInAs(final String name) {
        user = name;
        return this;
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
                            .reads(made.others(ran, (Got) each, all));
                });
            }
        }
        return outcome.tooLong(cut).madeIn(made.table()).reached(made.reached()).build();
    }

    // What a statement showed of the markers: those that broke a unique key, named a parent row that wasn't there or
    // were out of their column's range; and those longer than their column holds, with its size
    private Map<String, Integer> ran(final TryOutcome.TryOutcomeBuilder outcome, final Ran ran,
            final Collection<String> markers) {
        outcome.clashes(clashes.of(ran, markers)).lookups(parents.of(ran, markers))
                .overflows(TooLong.outOfRange(ran, markers)).overflows(tooLong.numbers(ran, markers));
        return tooLong.of(ran, markers);
    }

    /**
     * @param sent a try that made a row, though none of its INSERTs bound a value it traced, as a body of rows' ids
     *     and examples alone is
     * @param values every value its body sent
     * @return the table of the INSERT that bound the most of them, if it bound two: one, such as a 1, may be any id
     */
    public Optional<String> madeBy(final TrySent sent, final Collection<String> values) {
        final MadeIn made = new MadeIn(values);
        reader.read(sent.getLines()).stream().filter(Ran.class::isInstance).forEach(each -> made.read((Ran) each));
        return made.boundTwice();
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
                        .ifPresent(conditions -> lookups.add(lookup(conditions, marker, got))));
        return got.isGeneratedKeys() ? Collections.<Lookup>emptyList() : lookups;
    }

    private Lookup lookup(final RowConditions conditions, final String marker, final Got got) {
        return Lookup.builder().table(conditions.getTable()).column(conditions.getLookedUpBy()).value(marker)
                .found(!got.isEmpty()).user(marker.equals(user)).referred(referred.contains(pair(conditions.getTable(),
                        conditions.getLookedUpBy()))).conditions(conditions).build();
    }

    static List<String> pair(final String table, final String column) {
        return Arrays.asList(LookupConditions.plain(table), LookupConditions.plain(column));
    }
}
