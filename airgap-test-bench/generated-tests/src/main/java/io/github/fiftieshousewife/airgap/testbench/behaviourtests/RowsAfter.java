package io.github.fiftieshousewife.airgap.testbench.behaviourtests;

import io.github.fiftieshousewife.airgap.agentapi.json.Values;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The rows each table a behaviour wrote held after it, which its test checks once the request is sent: the table's
// first state any later behaviour met, as the stand-in keeps a written table's state only when a statement next names
// it, and a later write keeps it first. Each is checked leaving out the keys, dates and times a test's run makes
// afresh (~made). A table no later behaviour met is left unchecked.
final class RowsAfter {

    static final String KEY = "rows_after";
    private static final String MADE = ";~made";

    private RowsAfter() {
    }

    // all: every behaviour, in the order sent; at: the place of the one that wrote
    static List<String> of(final List<?> all, final int at) {
        final List<String> states = new ArrayList<>();
        Values.texts((Map<?, ?>) all.get(at), "writes").forEach(table -> firstMet(all, at, table)
                .ifPresent(state -> states.add(state + MADE)));
        return states;
    }

    private static Optional<String> firstMet(final List<?> all, final int at, final String table) {
        for (int later = at + 1; later < all.size(); later++) {
            final Optional<String> met = Values.texts((Map<?, ?>) all.get(later), "data").stream()
                    .filter(state -> state.contains("/" + table + "@")).findFirst();
            if (met.isPresent()) {
                return met;
            }
        }
        return Optional.empty();
    }
}
