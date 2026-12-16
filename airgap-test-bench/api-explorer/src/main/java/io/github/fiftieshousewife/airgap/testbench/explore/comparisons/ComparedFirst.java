package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * The values the code takes for each of a create's fields: first those the comparisons its last request met show (see
 * {@link ComparedValues}), what the code did, read after every try; then, when the try met an exception, those read
 * from its class files near the exception's frame.
 */
public final class ComparedFirst implements BiFunction<Fault, Set<String>, Map<String, List<String>>> {

    private final BiFunction<Fault, Set<String>, Map<String, List<String>>> read;
    private final ServerFaults faults;
    private final ComparisonRecords records;

    /**
     * @param read the values read from the class files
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
    public Map<String, List<String>> apply(final Fault fault, final Set<String> names) {
        final Map<String, Set<String>> values = new LinkedHashMap<>();
        compared(names).forEach((name, each) -> values.computeIfAbsent(name, ignored -> new LinkedHashSet<>())
                .addAll(each));
        final Map<String, List<String>> near = fault == null ? Collections.emptyMap() : read.apply(fault, names);
        near.forEach((name, each) -> values.computeIfAbsent(name,
                ignored -> new LinkedHashSet<>()).addAll(each));
        final Map<String, List<String>> taken = new LinkedHashMap<>();
        values.forEach((name, each) -> taken.put(name, new ArrayList<>(each)));
        return taken;
    }

    private Map<String, List<String>> compared(final Set<String> names) {
        try {
            return ComparedValues.of(records.of(faults.lastId()), faults.lastBody(), names);
        } catch (IOException unread) {
            throw new UncheckedIOException(unread);
        }
    }
}
