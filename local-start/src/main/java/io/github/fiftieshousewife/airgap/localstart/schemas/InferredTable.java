package io.github.fiftieshousewife.airgap.localstart.schemas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A table inferred from the statements that name it: its columns in the order first seen, and who sent them. */
public final class InferredTable {

    private final String name;
    private final Map<String, InferredColumn> columns = new LinkedHashMap<>();
    private final Set<String> callers = new LinkedHashSet<>();
    private final Set<String> notes = new LinkedHashSet<>();
    private boolean written;

    InferredTable(final String name) {
        this.name = name;
    }

    /** @return its name, with its schema if it was named with one */
    public String getName() {
        return name;
    }

    /** @return its columns: its key first, as keys mostly are, then the others in the order first seen */
    public List<InferredColumn> getColumns() {
        final List<InferredColumn> ordered = new ArrayList<>(columns.values());
        final InferredColumn key = key();
        if (key != null) {
            ordered.remove(key);
            ordered.add(0, key);
        }
        return ordered;
    }

    /** @return what a person should know of it */
    public Set<String> getNotes() {
        return Collections.unmodifiableSet(notes);
    }

    /** @return the code that sent each statement naming it, each once, in the order seen */
    public List<String> getCallers() {
        return new ArrayList<>(callers);
    }

    /** @return whether any statement writes to it; one only ever read may be a view */
    public boolean isWritten() {
        return written;
    }

    InferredColumn column(final String column) {
        return columns.computeIfAbsent(column, InferredColumn::new);
    }

    boolean has(final String column) {
        return columns.containsKey(column);
    }

    InferredColumn key() {
        return columns.values().stream().filter(column -> column.getKey() != null).findFirst().orElse(null);
    }

    void note(final String note) {
        notes.add(note);
    }

    void sentBy(final String caller) {
        callers.add(caller);
    }

    void setWritten() {
        written = true;
    }
}
