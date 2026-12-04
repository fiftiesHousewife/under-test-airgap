package io.github.fiftieshousewife.airgap.localstart.schemas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** The schema inferred for one database: its tables by name, and what a person should know of it as a whole. */
public final class InferredSchema {

    private final Map<String, InferredTable> tables = new TreeMap<>();
    private final Set<String> notes = new LinkedHashSet<>();

    /** @return its tables, by name */
    public List<InferredTable> getTables() {
        return new ArrayList<>(tables.values());
    }

    /** @return what a person should know, such as the foreign keys its joins suggest, not created */
    public Set<String> getNotes() {
        return Collections.unmodifiableSet(notes);
    }

    /** @param name a table's name @return the table, or null if none was inferred */
    public InferredTable find(final String name) {
        return tables.get(name);
    }

    InferredTable table(final String name) {
        return tables.computeIfAbsent(name, InferredTable::new);
    }

    void leaveOut(final Set<String> names) {
        tables.keySet().removeIf(name -> names.contains(name.toLowerCase(Locale.ROOT)));
    }

    void note(final String note) {
        notes.add(note);
    }
}
