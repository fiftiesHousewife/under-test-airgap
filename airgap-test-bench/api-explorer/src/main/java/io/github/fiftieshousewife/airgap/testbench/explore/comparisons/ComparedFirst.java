package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.Evidence;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.ReadRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

/**
 * The rules the code shows for each of a create's fields after a try: first those the comparisons its last request
 * met show (see {@link ReadRules#compared}), what the code did, read after every try; then, when the try met an
 * exception, the values read from its class files near the exception's frame, as values to try.
 */
public final class ComparedFirst implements BiFunction<Fault, Set<String>, List<Rule>> {

    private final BiFunction<Fault, Set<String>, Map<String, List<String>>> read;
    private final ServerFaults faults;
    private final ComparisonRecords records;

    /**
     * @param read the values read from the class files, by the last part of a field's name
     * @param faults the ids and bodies the explorer sent
     * @param records the comparisons the agent kept
     */
    public ComparedFirst(final BiFunction<Fault, Set<String>, Map<String, List<String>>> read,
            final ServerFaults faults, final ComparisonRecords records) {
        this.read = read;
        this.faults = faults;
        this.records = records;
    }

    @Override
    public List<Rule> apply(final Fault fault, final Set<String> paths) {
        final List<Rule> rules = new ArrayList<>(compared());
        if (fault != null) {
            final Set<String> names = paths.stream().map(ComparedValues::lastPart)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            rules.addAll(ReadRules.byLastPart(read.apply(fault, names), paths, Rule.builder().path("").keyword("")
                    .evidence(Evidence.BYTECODE).where(fault.getAt()).build()));
        }
        return rules;
    }

    private List<Rule> compared() {
        try {
            final String id = faults.lastId();
            return ReadRules.compared(records.of(id), faults.lastBody(), id);
        } catch (IOException unread) {
            throw new UncheckedIOException(unread);
        }
    }
}
