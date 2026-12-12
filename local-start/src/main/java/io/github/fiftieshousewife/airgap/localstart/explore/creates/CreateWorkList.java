package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The creates, run in turn, each once. A create whose lookup finds no row asks for one and goes on once it has it:
 * the creates not yet run are run, in order, until one makes a row in the lookup's table; if none does, or the rows
 * creates made don't meet the lookup, a row is made with SQL. A create that asks again for a lookup, by the same
 * conditions and value, that a row was made with SQL for ends there.
 */
public final class CreateWorkList implements RowMaker {

    private final RowMaker withSql;
    private final Deque<CreateRun> pending = new ArrayDeque<>();
    private final Set<String> madeIn = new HashSet<>();
    private final Set<List<Object>> madeWithSql = new HashSet<>();
    private final Map<String, Next> ends = new LinkedHashMap<>();

    /** @param withSql what makes a row with SQL */
    public CreateWorkList(final RowMaker withSql) {
        this.withSql = withSql;
    }

    /**
     * @param creates the creates, in the order to run them
     * @return how each create ended, by its name
     */
    public Map<String, Next> run(final List<CreateRun> creates) {
        pending.addAll(creates);
        while (!pending.isEmpty()) {
            runOne(pending.poll());
        }
        return new LinkedHashMap<>(ends);
    }

    @Override
    public Optional<String> make(final Lookup lookup) {
        if (!madeIn.contains(lookup.getTable()) && createdIn(lookup.getTable())) {
            return Optional.empty();
        }
        if (!madeWithSql.add(Arrays.asList(lookup.getTable(), lookup.getConditions(), lookup.getValue()))) {
            return Optional.of("A row made with SQL in " + lookup.getTable() + " didn't meet its lookup");
        }
        return withSql.make(lookup);
    }

    // Whether one of the creates not yet run, run in order until one does, made a row in the table
    private boolean createdIn(final String table) {
        while (!pending.isEmpty()) {
            if (table.equals(runOne(pending.poll()))) {
                return true;
            }
        }
        return false;
    }

    // The table the create made a row in, if it made one
    private String runOne(final CreateRun create) {
        final Next next = create.run(this);
        ends.put(create.name(), next);
        if (next.getStep() != Next.Step.MADE) {
            return "";
        }
        madeIn.add(next.getText());
        return next.getText();
    }
}
