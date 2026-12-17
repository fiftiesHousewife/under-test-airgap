package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

/**
 * The creates, in two passes. The survey runs each until its first lookup that needs a row, which ends it, and learns
 * the table its INSERTs reached (see TableOwners). The creates that ended needing a row then run again, by their
 * tables' levels, lowest first. A lookup needing a row of a table whose create hasn't run again runs that create; of a
 * table no create is known to make, the waiting creates whose tables aren't known; of a table whose create made rows,
 * none meeting it, the actions on the newest (see {@link #withActionsFirst}), else the create once more. Only then, or
 * while its create runs, is a row made with SQL, for the field that asked; a lookup missing by its id ends the asking
 * create. A join table's row relating two ids is made with SQL at once. A lookup of a table whose create made no row
 * ends the asking create, blocked by it, as do more than {@link #MOST_ROWS_ASKED} rows asked for, or rows that can't be
 * read. A survey that ends the run (see {@link #endingAtTheSurvey}) leaves the rest.
 */
public final class CreatesInOrder implements RowMaker {

    public static final int MOST_ROWS_ASKED = 20;

    private final RowMaker withSql;
    private final ToIntFunction<String> levels;
    private final TableOwners owners = new TableOwners();
    private final List<CreateRun> pending = new ArrayList<>();
    private final Deque<String> running = new ArrayDeque<>();
    private final Map<String, Integer> asked = new HashMap<>();
    private final Set<List<String>> madeWithSql = new HashSet<>();
    private final Set<List<String>> remade = new HashSet<>();
    private final Map<String, Next> ends = new LinkedHashMap<>();
    private Predicate<Lookup> movedByActions = ignored -> false;
    private BooleanSupplier surveyEnds = () -> false;
    private boolean surveying;

    /** @param withSql what makes a row with SQL @param levels each table's level, the highest int for none */
    public CreatesInOrder(final RowMaker withSql, final ToIntFunction<String> levels) {
        this.withSql = withSql;
        this.levels = levels;
    }

    /** @param moved whether actions on a table's rows moved one to meet the lookup @return these, actions first */
    public CreatesInOrder withActionsFirst(final Predicate<Lookup> moved) {
        this.movedByActions = moved;
        return this;
    }

    /** @return the create running now, which asks for the rows made, or none */
    public String asking() {
        return running.isEmpty() ? "" : running.peek();
    }

    /** @param ends whether the survey ends the run, as a login found in it does @return these creates */
    public CreatesInOrder endingAtTheSurvey(final BooleanSupplier ends) {
        this.surveyEnds = ends;
        return this;
    }

    /** @param creates the creates, in the order to survey them @return how each create ended, by its name */
    public Map<String, Next> run(final List<CreateRun> creates) {
        surveying = true;
        creates.forEach(this::runOne);
        surveying = false;
        if (surveyEnds.getAsBoolean()) {
            return new LinkedHashMap<>(ends);
        }
        pending.addAll(creates.stream().filter(create -> ends.get(create.name()).getStep() == Next.Step.NEEDS_ROW)
                .sorted(Comparator.comparingInt(create -> levels.applyAsInt(create.reached())))
                .collect(Collectors.toList()));
        while (!pending.isEmpty()) {
            runOne(pending.remove(0));
        }
        return new LinkedHashMap<>(ends);
    }

    @Override
    public GivenRow make(final Lookup lookup) {
        if (surveying) {
            return GivenRow.ended(Next.needsRow(lookup));
        }
        if (asked.merge(running.peek(), 1, Integer::sum) > MOST_ROWS_ASKED) {
            return GivenRow.ended(Next.stopped(String.format(Locale.ROOT, "Asked for more than %d rows",
                    MOST_ROWS_ASKED)));
        }
        return lookup.isRelating() ? sql(lookup) : fromCreates(lookup);
    }

    private GivenRow fromCreates(final Lookup lookup) {
        final CreateRun owner = owners.of(lookup.getTable());
        if (owner == null) {
            return owners.found(lookup.getTable(), pending, this::runOne).orElseGet(() -> sql(lookup));
        }
        return running.contains(owner.name()) ? sql(lookup) : fromOwner(owner, lookup);
    }

    // The row from the create of the lookup's table: it runs if it hasn't yet; if it made a row before, see madeBefore
    private GivenRow fromOwner(final CreateRun owner, final Lookup lookup) {
        if (pending.remove(owner)) {
            return runOne(owner).isMade() ? GivenRow.lookAgain() : GivenRow.ended(Next.blocked(owner.name()));
        }
        return ends.get(owner.name()).isMade() ? madeBefore(owner, lookup) : GivenRow.ended(Next.blocked(owner.name()));
    }

    // Rows the create made, none meeting the lookup: actions first, then it runs once more for each create asking
    private GivenRow madeBefore(final CreateRun owner, final Lookup lookup) {
        return movedByActions.test(lookup) || remade.add(Arrays.asList(running.peek(), owner.name()))
                && runOne(owner).isMade() ? GivenRow.lookAgain() : sql(lookup);
    }

    // A row made with SQL, unless the lookup is by the id of one made before, which then didn't meet it
    private GivenRow sql(final Lookup lookup) {
        if (madeWithSql.contains(Arrays.asList(lookup.getTable(), lookup.madeAs(lookup.getValue())))) {
            return GivenRow.ended(Next.stopped("The row made with SQL in " + lookup.getTable() + " missed its lookup"));
        }
        final GivenRow given = withSql.make(lookup);
        Optional.ofNullable(given.getId())
                .ifPresent(id -> madeWithSql.add(Arrays.asList(lookup.getTable(), lookup.madeAs(id))));
        return given;
    }

    private Next runOne(final CreateRun create) {
        running.push(create.name());
        Next end;
        try {
            end = create.run(this);
            owners.learn(create);
        } catch (RowsUnread unread) {
            end = Next.stopped(String.format(Locale.ROOT, "The stand-in database couldn't be read: %s",
                    unread.getMessage()));
        }
        running.pop();
        ends.merge(create.name(), end, (before, now) -> before.isMade() && !now.isMade() ? before : now);
        return end;
    }
}
