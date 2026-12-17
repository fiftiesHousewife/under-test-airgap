package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.SentDates;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Evidence;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.ReadRules;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

/**
 * The rules the code shows for each of a create's fields after a try: first those the comparisons its last request
 * met show (see {@link ReadRules#compared}), what the code did, read after every try, less those at places an earlier
 * try of the create got past (see {@link PassedPlaces}); then, when the try met an exception, the values read from its
 * class files near the exception's frame, as values to try.
 */
public final class ComparedFirst implements BiFunction<Fault, Set<String>, List<Rule>> {

    private static final String ISO = "yyyy-MM-dd";
    private final BiFunction<Fault, Set<String>, Map<String, List<String>>> read;
    private final ServerFaults faults;
    private final ComparisonRecords records;
    private final Map<Set<String>, Map<String, List<Comparison>>> triesByCreate = new HashMap<>();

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
        final List<Rule> rules = new ArrayList<>(compared(paths));
        if (fault != null) {
            final Set<String> names = paths.stream().map(ComparedValues::lastPart)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            rules.addAll(ReadRules.byLastPart(read.apply(fault, names), paths, Rule.builder().path("").keyword("")
                    .evidence(Evidence.BYTECODE).where(fault.getAt()).build()));
        }
        return rules;
    }

    // The comparisons read with each date the body sent as ISO text, as the agent writes the dates it compared; the
    // days they give a date sent in another pattern written back in it
    private List<Rule> compared(final Set<String> paths) {
        final String id = faults.lastId();
        final Map<String, String> patterns = new LinkedHashMap<>();
        final Map<String, String> body = new LinkedHashMap<>(faults.lastBody());
        faults.lastBody().forEach((path, value) -> SentDates.patternOf(value)
                .filter(pattern -> !ISO.equals(pattern))
                .ifPresent(pattern -> {
                    patterns.put(path, pattern);
                    body.put(path, SentDates.rewritten(value, ISO));
                }));
        try {
            return ReadRules.compared(tried(paths, id), body, id).stream()
                    .map(rule -> inPattern(rule, patterns.get(rule.getPath())))
                    .collect(Collectors.toList());
        } catch (IOException unread) {
            throw new UncheckedIOException(unread);
        }
    }

    // The try's comparisons, with the places an earlier try of the same create, told by its fields, got past
    private TriedComparisons tried(final Set<String> paths, final String id) throws IOException {
        final Map<String, List<Comparison>> tries = triesByCreate.computeIfAbsent(new HashSet<>(paths),
                ignored -> new LinkedHashMap<>());
        final List<Comparison> now = records.of(id);
        tries.remove(id);
        final TriedComparisons tried = new TriedComparisons(now, PassedPlaces.of(now, new ArrayList<>(tries.values())));
        tries.put(id, now);
        return tried;
    }

    private static Rule inPattern(final Rule rule, final String pattern) {
        return pattern == null ? rule : rule.toBuilder()
                .clearValues()
                .values(rule.getValues().stream()
                        .map(value -> SentDates.rewritten(value, pattern))
                        .collect(Collectors.toList()))
                .build();
    }
}
