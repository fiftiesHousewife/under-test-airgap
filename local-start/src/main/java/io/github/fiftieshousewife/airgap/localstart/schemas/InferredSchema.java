package io.github.fiftieshousewife.airgap.localstart.schemas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** The schema inferred for one database: its tables by name, and what a person should know of it as a whole. */
public final class InferredSchema {

    private final Map<String, InferredTable> tables = new TreeMap<>();
    private final Set<String> notes = new LinkedHashSet<>();
    private final Set<String> sequences = new TreeSet<>();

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

    /** @return the sequences the application takes values from, by name */
    public Set<String> getSequences() {
        return Collections.unmodifiableSet(sequences);
    }

    void addSequences(final Set<String> names) {
        sequences.addAll(names);
    }

    /**
     * @param dialect the database's dialect
     * @return every table and column, with every piece of evidence of each column's type and the type chosen, as the
     *     evidence file writes it
     */
    public Map<String, Object> described(final String dialect) {
        final Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("dialect", dialect);
        schema.put("tables", tables.values().stream().map(InferredTable::described).collect(Collectors.toList()));
        schema.put("sequences", new ArrayList<>(sequences));
        schema.put("notes", new ArrayList<>(notes));
        return schema;
    }

    void note(final String note) {
        notes.add(note);
    }
}
