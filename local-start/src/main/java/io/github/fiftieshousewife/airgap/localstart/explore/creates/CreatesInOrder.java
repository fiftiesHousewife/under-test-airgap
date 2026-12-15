package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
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
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

/**
 * The creates, in two passes. The survey runs each in turn until its first lookup that needs a row, which ends it, and
 * learns from each the table its INSERTs reached. Then the creates that ended needing a row run again, in the order of
 * their tables' levels, lowest first, one whose table wasn't learned last. A lookup that needs a row of a table whose
 * create hasn't run again yet runs that create, and only that one; a lookup of a table whose create made a row, but
 * not a row that meets it, has the actions on the newest row sent until it does (see {@link #withActionsFirst}),
 * else, as a lookup of a table no create reached, or whose create is running, gets a row made with SQL; and
 * a lookup of a table whose create ended without a row ends the asking create, blocked by it. A row made with SQL goes
 * to the field that asked for it; a lookup that then misses by that row's id ends the asking create there. A create
 * that asks for rows more than {@link #MOST_ROWS_ASKED} times after the survey, or whose rows couldn't be read, ends
 * there, and the next create runs. A survey that ends the run (see {@link #endingAtTheSurvey}) leaves the rest.
 */
public final class CreatesInOrder implements RowMaker {

    public static final int MOST_ROWS_ASKED = 20;

    private final RowMaker withSql;
    private final ToIntFunction<String> levels;
    private final Map<String, CreateRun> byTable = new HashMap<>();
    private final List<CreateRun> pending = new ArrayList<>();
    private final Deque<String> running = new ArrayDeque<>();
    private final Map<String, Integer> asked = new HashMap<>();
    private final Set<List<String>> madeWithSql = new HashSet<>();
    private final Map<String, Next> ends = new LinkedHashMap<>();
    private Predicate<Lookup> movedByActions = ignored -> false;
    private BooleanSupplier surveyEnds = () -> false;
    private boolean surveying;

    /**
     * @param withSql what makes a row with SQL
     * @param levels each table's level in the order of the tables, the highest int for one with no level
     */
    public CreatesInOrder(final RowMaker withSql, final ToIntFunction<String> levels) {
        this.withSql = withSql;
        this.levels = levels;
    }

    /** @param moved whether actions on a table's rows moved one to meet the lookup @return these, actions first */
    public CreatesInOrder withActionsFirst(final Predicate<Lookup> moved) {
        this.movedByActions = moved;
        return this;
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
        creates.stream().filter(create -> !create.reached().isEmpty())
                .forEach(create -> byTable.putIfAbsent(create.reached(), create));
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
        final CreateRun owner = byTable.get(lookup.getTable());
        return owner == null || running.contains(owner.name()) ? sql(lookup) : fromOwner(owner, lookup);
    }

    // The row from the create of the lookup's table: it runs if it hasn't yet; if it made a row before, the rows it
    // made don't meet the lookup, so the actions on them are sent first, and a row made with SQL only if none moves
    // one so that it meets it
    private GivenRow fromOwner(final CreateRun owner, final Lookup lookup) {
        if (pending.remove(owner)) {
            return isMade(runOne(owner)) ? GivenRow.lookAgain() : GivenRow.ended(Next.blocked(owner.name()));
        }
        if (!isMade(ends.get(owner.name()))) {
            return GivenRow.ended(Next.blocked(owner.name()));
        }
        return movedByActions.test(lookup) ? GivenRow.lookAgain() : sql(lookup);
    }

    // A row made with SQL, unless the lookup is by the id of one made before, which then didn't meet it
    private GivenRow sql(final Lookup lookup) {
        if (madeWithSql.contains(Arrays.asList(lookup.getTable(), lookup.getValue()))) {
            return GivenRow.ended(Next.stopped("A row made with SQL in " + lookup.getTable()
                    + " didn't meet its lookup"));
        }
        final GivenRow given = withSql.make(lookup);
        if (given.getId() != null) {
            madeWithSql.add(Arrays.asList(lookup.getTable(), given.getId()));
        }
        return given;
    }

    private static boolean isMade(final Next end) {
        return end.getStep() == Next.Step.MADE;
    }

    private Next runOne(final CreateRun create) {
        running.push(create.name());
        Next end;
        try {
            end = create.run(this);
        } catch (RowsUnread unread) {
            end = Next.stopped(String.format(Locale.ROOT, "The stand-in database couldn't be read: %s",
                    unread.getMessage()));
        }
        running.pop();
        ends.put(create.name(), end);
        return end;
    }
}
