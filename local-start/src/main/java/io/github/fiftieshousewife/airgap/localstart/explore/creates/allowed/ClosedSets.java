package io.github.fiftieshousewife.airgap.localstart.explore.creates.allowed;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Where a field's closed sets meet: an enum, the constants the code compares it with, the API document's list, before
 * the first try; and after a failure, the values it offers, from the code, a validator, a CHECK or a message, met with
 * those. Given firmest first, the values every set holds, in the firmest set's order;
 * where they hold none in common, the firmest set's values, as an empty intersection doesn't end the create. A set
 * with no values is no constraint and is passed over.
 */
public final class ClosedSets {

    private ClosedSets() {
    }

    /**
     * @param firmestFirst each source's values for the field, the firmest source first
     * @return the field's allowed values; none if no source holds any
     */
    public static List<String> combined(final List<List<String>> firmestFirst) {
        final List<List<String>> sets = firmestFirst.stream().filter(set -> set != null && !set.isEmpty())
                .collect(Collectors.toList());
        if (sets.isEmpty()) {
            return Collections.emptyList();
        }
        final List<String> common = new ArrayList<>(sets.get(0));
        sets.subList(1, sets.size()).forEach(common::retainAll);
        return common.isEmpty() ? sets.get(0) : common;
    }
}
