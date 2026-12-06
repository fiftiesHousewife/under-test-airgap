package io.github.fiftieshousewife.airgap.localstart.schemas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** A column of an inferred table: its name, every piece of evidence of its type, and what a person should know. */
public final class InferredColumn {

    private final String name;
    private final List<Evidence> evidence = new ArrayList<>();
    private final Set<String> notes = new LinkedHashSet<>();
    private String key;
    private boolean identity;

    InferredColumn(final String name) {
        this.name = name;
    }

    /** @return its name */
    public String getName() {
        return name;
    }

    /** @return the type chosen from its evidence, with its name's suggestion as the last resort */
    public TypeChoice getType() {
        final List<Evidence> all = new ArrayList<>(evidence);
        final String named = SqlTypes.ofName(name);
        if (named != null) {
            all.add(new Evidence(Evidence.NAME, named, "its name"));
        }
        return TypeChoice.of(all);
    }

    /** @return what was seen of it, each once, in the order seen */
    public List<String> getSeen() {
        final Set<String> seen = new LinkedHashSet<>();
        evidence.forEach(each -> seen.add(each.getWhat()));
        return new ArrayList<>(seen);
    }

    /** @return what a person should know of it, such as the tables it might be in instead */
    public Set<String> getNotes() {
        return Collections.unmodifiableSet(notes);
    }

    /** @return why it is taken as its table's key, or null if it isn't */
    public String getKey() {
        return key;
    }

    /** @return whether the database gives it a value when an INSERT leaves it out or gives it NULL */
    public boolean isIdentity() {
        return identity;
    }

    void add(final Evidence each) {
        if (each.getType() != null) {
            evidence.add(each);
        }
    }

    // Two columns compared with each other hold the same kind of value, so each takes the other's type, where more than
    // a name tells it, as evidence weaker than its own use but stronger than its name; then their made-up rows agree
    static void joined(final InferredColumn one, final InferredColumn other) {
        final TypeChoice ones = one.getType();
        one.takeJoined(other.getType());
        other.takeJoined(ones);
    }

    private void takeJoined(final TypeChoice other) {
        if (other.getAsk() == null) {
            add(new Evidence(Evidence.LOOSE, other.getType(), "a join"));
        }
    }

    // Its chosen type, why a person should choose it, its key and every piece of evidence, for the evidence file
    Map<String, Object> described() {
        final Map<String, Object> column = new LinkedHashMap<>();
        final TypeChoice type = getType();
        column.put("name", name);
        column.put("type", type.getType());
        column.put("needs_person", type.getAsk() != null);
        if (type.getAsk() != null) {
            column.put("ask", type.getAsk());
        }
        if (key != null) {
            column.put("key", key);
        }
        if (identity) {
            column.put("identity", true);
        }
        column.put("evidence", evidence.stream().map(Evidence::described).collect(Collectors.toList()));
        column.put("notes", new ArrayList<>(notes));
        return column;
    }

    void note(final String note) {
        notes.add(note);
    }

    void setKey(final String why) {
        key = why;
    }

    void setIdentity() {
        identity = true;
    }
}
