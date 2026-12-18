package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Supplier;

// The tables a create's tries wrote to: the table the latest INSERT they reached went to, and, until one reached an
// INSERT, the tables the code of the methods each try entered saves a row in (see SavedTables)
final class TriedTables {

    private final Set<String> savedByCode = new LinkedHashSet<>();
    private String insertTable = "";

    synchronized void after(final String insertReached, final Supplier<Set<String>> savedByTry) {
        if (insertReached != null) {
            insertTable = insertReached;
        } else if (insertTable.isEmpty()) {
            savedByCode.addAll(savedByTry.get());
        }
    }

    synchronized String reached() {
        return insertTable;
    }

    synchronized Set<String> saved() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(savedByCode));
    }
}
