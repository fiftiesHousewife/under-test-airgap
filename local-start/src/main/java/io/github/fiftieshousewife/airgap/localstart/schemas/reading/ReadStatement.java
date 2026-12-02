package io.github.fiftieshousewife.airgap.localstart.schemas.reading;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What one statement's shape says of the tables it reaches (see {@link StatementReader}): the tables and their
 * aliases, the columns it names, the column each placeholder is compared with or written to, an INSERT's columns or
 * its values by position, a column compared alone in its WHERE clause, its joins, and the names its results are given.
 */
public final class ReadStatement {

    private final String kind;
    private final Set<String> tables = new LinkedHashSet<>();
    private final Map<String, String> aliases = new HashMap<>();
    private final Map<Integer, Reference> references = new LinkedHashMap<>();
    private final List<Comparison> comparisons = new ArrayList<>();
    private final List<Reference[]> joins = new ArrayList<>();
    private final Map<String, Reference> resultNames = new HashMap<>();
    private final Set<String> made = new HashSet<>();
    private final Set<Integer> taken = new HashSet<>();
    private final Values values = new Values();
    private Reference soleKey;

    ReadStatement(final String kind) {
        this.kind = kind;
    }

    /** @return the statement's first word, lowercased: select, insert, update, delete, create, with and the like */
    public String getKind() {
        return kind;
    }

    /** @return the tables it names, in the order named, but for those it makes itself and its CTEs */
    public List<String> getTables() {
        final List<String> named = new ArrayList<>(tables);
        named.removeAll(made);
        return named;
    }

    /**
     * @param qualifier a table's name or alias, as a column was named with it
     * @return the table, or null if it names none in this statement
     */
    public String tableOf(final String qualifier) {
        return aliases.get(qualifier);
    }

    /** @return the columns it names, in order, but for the names it gives its results (ORDER BY total) */
    public List<Reference> getReferences() {
        final List<Reference> columns = new ArrayList<>();
        references.values().stream().filter(reference -> reference.getQualifier() != null
                || !resultNames.containsKey(reference.getColumn())).forEach(columns::add);
        return columns;
    }

    /** @return each placeholder compared with or written to a column */
    public List<Comparison> getComparisons() {
        return Collections.unmodifiableList(comparisons);
    }

    /** @return each pair of columns it compares with each other ({@code o.customer_id = c.id}) */
    public List<Reference[]> getJoins() {
        return Collections.unmodifiableList(joins);
    }

    /** @param column a column read by name from its results @return whether that is a name the statement gave */
    public boolean namesResult(final String column) {
        return resultNames.containsKey(column);
    }

    /**
     * @param name a name the statement gives a result ({@code o.status AS status3_0_}, as Hibernate writes)
     * @return the column that result is, or null if it is no column, or the statement gives no such name
     */
    public Reference resultColumn(final String name) {
        return resultNames.get(name);
    }

    /** @return the tables it makes itself (CREATE TABLE), which are never inferred, and its CTEs */
    public Set<String> getMade() {
        return Collections.unmodifiableSet(made);
    }

    /** @return an INSERT's values: its columns, or how many it gives by position and which are NULL */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP", justification = "Values is changed only in this package, as read")
    public Values getValues() {
        return values;
    }

    /** @return the column compared alone with a placeholder in its WHERE clause ({@code WHERE id = ?}), or null */
    public Reference getSoleKey() {
        return soleKey;
    }

    void addTable(final String table) {
        tables.add(table);
        aliases.put(table, table);
        aliases.put(table.substring(table.lastIndexOf('.') + 1), table);
    }

    void addAlias(final String alias, final String table) {
        aliases.put(alias, table);
    }

    void addMade(final String table) {
        made.add(table);
    }

    void addReference(final int at, final Reference reference) {
        references.put(at, reference);
    }

    Reference referenceAt(final int at) {
        return references.get(at);
    }

    void addComparison(final Comparison comparison) {
        comparisons.add(comparison);
    }

    void addJoin(final Reference left, final Reference right) {
        joins.add(new Reference[] {left, right});
    }

    void addResultName(final String name, final Reference column) {
        resultNames.put(name, column);
    }

    void take(final int at) {
        taken.add(at);
    }

    boolean isTaken(final int at) {
        return taken.contains(at);
    }

    void setSoleKey(final Reference column) {
        soleKey = column;
    }
}
