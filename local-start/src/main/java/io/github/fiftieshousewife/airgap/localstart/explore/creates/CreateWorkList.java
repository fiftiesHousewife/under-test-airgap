package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

/**
 * The creates, in two passes. The survey runs each in turn until its first lookup that needs a row, which ends it, and
 * learns from each the table its INSERTs reached. Then the creates that ended needing a row run again, in the order of
 * their tables' levels, lowest first, one whose table wasn't learned last. A lookup that needs a row of a table whose
 * create hasn't run again yet runs that create, and only that one; a lookup of a table whose create made a row, but
 * not a row that meets it, or of a table no create reached, or whose create is running, gets a row made with SQL; and
 * a lookup of a table whose create ended without a row ends the asking create, blocked by it. A create that asks again
 * for a lookup, by the same conditions and value, that a row was made with SQL for ends there.
 */
public final class CreateWorkList implements RowMaker {

    private final RowMaker withSql;
    private final ToIntFunction<String> levels;
    private final Map<String, CreateRun> byTable = new HashMap<>();
    private final List<CreateRun> pending = new ArrayList<>();
    private final Set<String> running = new HashSet<>();
    private final Set<List<Object>> madeWithSql = new HashSet<>();
    private final Map<String, Next> ends = new LinkedHashMap<>();
    private boolean surveying;

    /**
     * @param withSql what makes a row with SQL
     * @param levels each table's level in the order of the tables, the highest int for one with no level
     */
    public CreateWorkList(final RowMaker withSql, final ToIntFunction<String> levels) {
        this.withSql = withSql;
        this.levels = levels;
    }

    /**
     * @param creates the creates, in the order to survey them
     * @return how each create ended, by its name
     */
    public Map<String, Next> run(final List<CreateRun> creates) {
        surveying = true;
        creates.forEach(this::runOne);
        creates.stream().filter(create -> !create.reached().isEmpty())
                .forEach(create -> byTable.putIfAbsent(create.reached(), create));
        surveying = false;
        pending.addAll(creates.stream().filter(create -> ends.get(create.name()).getStep() == Next.Step.NEEDS_ROW)
                .sorted(Comparator.comparingInt(create -> levels.applyAsInt(create.reached())))
                .collect(Collectors.toList()));
        while (!pending.isEmpty()) {
            runOne(pending.remove(0));
        }
        return new LinkedHashMap<>(ends);
    }

    @Override
    public Optional<Next> make(final Lookup lookup) {
        if (surveying) {
            return Optional.of(Next.needsRow(lookup));
        }
        final CreateRun owner = byTable.get(lookup.getTable());
        return owner == null || running.contains(owner.name()) ? sql(lookup) : fromOwner(owner, lookup);
    }

    // The row from the create of the lookup's table: it runs if it hasn't yet; if it made a row before, the rows it
    // made don't meet the lookup, so one is made with SQL
    private Optional<Next> fromOwner(final CreateRun owner, final Lookup lookup) {
        if (pending.remove(owner)) {
            return isMade(runOne(owner)) ? Optional.empty() : Optional.of(Next.blocked(owner.name()));
        }
        return isMade(ends.get(owner.name())) ? sql(lookup) : Optional.of(Next.blocked(owner.name()));
    }

    private Optional<Next> sql(final Lookup lookup) {
        if (!madeWithSql.add(Arrays.asList(lookup.getTable(), lookup.getConditions(), lookup.getValue()))) {
            return Optional.of(Next.stopped("A row made with SQL in " + lookup.getTable() + " didn't meet its lookup"));
        }
        return withSql.make(lookup);
    }

    private static boolean isMade(final Next end) {
        return end.getStep() == Next.Step.MADE;
    }

    private Next runOne(final CreateRun create) {
        running.add(create.name());
        final Next end = create.run(this);
        running.remove(create.name());
        ends.put(create.name(), end);
        return end;
    }
}
