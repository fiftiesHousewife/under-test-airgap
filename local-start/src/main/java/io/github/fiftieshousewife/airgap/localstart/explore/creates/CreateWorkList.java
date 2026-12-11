package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * The creates, run as a work list. Each create runs until it ends or waits on a lookup no row meets. A create that
 * makes a row in a table sets the creates waiting on that table running again. When every create has ended or waits,
 * the waited-on table of the lowest level gets a row made with SQL, from the first waiting lookup's conditions, and
 * its creates run again; rows of lower tables are so made first, and a row made with SQL has the rows it refers to. A
 * row is made with SQL once for a lookup's conditions: a create that waits on them again ends there.
 */
public final class CreateWorkList {

    private final ToIntFunction<String> levels;
    private final RowMaker maker;
    private final Deque<CreateRun> ready = new ArrayDeque<>();
    private final Map<String, List<CreateRun>> waiting = new LinkedHashMap<>();
    private final Map<CreateRun, Lookup> waitedOn = new HashMap<>();
    private final Set<List<Object>> madeWithSql = new HashSet<>();
    private final Map<String, Next> ends = new LinkedHashMap<>();

    /**
     * @param levels each table's level, from its foreign keys
     * @param maker what makes a row with SQL
     */
    public CreateWorkList(final ToIntFunction<String> levels, final RowMaker maker) {
        this.levels = levels;
        this.maker = maker;
    }

    /**
     * @param creates the creates, in the order to run them first
     * @return how each create ended, by its name
     */
    public Map<String, Next> run(final List<CreateRun> creates) {
        ready.addAll(creates);
        while (!ready.isEmpty() || !waiting.isEmpty()) {
            if (ready.isEmpty()) {
                makeLowestRow();
            } else {
                step(ready.poll());
            }
        }
        return new LinkedHashMap<>(ends);
    }

    private void step(final CreateRun create) {
        final Next next = create.run();
        if (next.getStep() == Next.Step.WAIT) {
            waitOn(create, next.getWaitingOn());
        } else {
            ends.put(create.name(), next);
            if (next.getStep() == Next.Step.MADE) {
                release(next.getText());
            }
        }
    }

    private void waitOn(final CreateRun create, final Lookup lookup) {
        if (madeWithSql.contains(keyOf(lookup))) {
            ends.put(create.name(), Next.stopped("A row made with SQL in " + lookup.getTable()
                    + " didn't meet its lookup"));
            return;
        }
        waiting.computeIfAbsent(lookup.getTable(), ignored -> new ArrayList<>()).add(create);
        waitedOn.put(create, lookup);
    }

    private void release(final String table) {
        Optional.ofNullable(waiting.remove(table)).ifPresent(ready::addAll);
    }

    private void makeLowestRow() {
        final String table = waiting.keySet().stream().min(Comparator.comparingInt(levels)).orElse("");
        final Lookup lookup = waitedOn.get(waiting.get(table).get(0));
        madeWithSql.add(keyOf(lookup));
        final Optional<String> failure = maker.make(lookup);
        if (failure.isPresent()) {
            waiting.remove(table).forEach(create -> ends.put(create.name(), Next.stopped(failure.get())));
        } else {
            release(table);
        }
    }

    private static List<Object> keyOf(final Lookup lookup) {
        return Arrays.asList(lookup.getTable(), lookup.getConditions());
    }
}
