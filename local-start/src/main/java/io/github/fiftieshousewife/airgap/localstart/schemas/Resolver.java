package io.github.fiftieshousewife.airgap.localstart.schemas;

import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Reference;
import java.util.List;
import java.util.Set;

// Places a column a statement names in its table: by the table or alias it was named with; in a statement on one
// table, that table; on several, the one already known to have it, or else the first, marked for a person with the
// others it might be in. Tables the application makes itself are never inferred, so their columns are passed over,
// as are names the statement gives its results.
final class Resolver {

    private final InferredSchema schema;
    private final Set<String> made;

    Resolver(final InferredSchema schema, final Set<String> made) {
        this.schema = schema;
        this.made = made;
    }

    InferredSchema getSchema() {
        return schema;
    }

    // The table, or null where it can't be told
    String tableOf(final ReadStatement read, final Reference reference) {
        if (reference.getQualifier() != null) {
            return usable(read.tableOf(reference.getQualifier()));
        }
        final List<String> tables = read.getTables();
        if (read.namesResult(reference.getColumn()) || tables.isEmpty()) {
            return null;
        }
        return tables.size() == 1 ? usable(tables.get(0)) : knownIn(tables, reference.getColumn());
    }

    InferredColumn column(final ReadStatement read, final Reference reference) {
        final String table = tableOf(read, reference);
        if (table != null) {
            return schema.table(table).column(reference.getColumn());
        }
        final boolean unplaced = reference.getQualifier() == null && read.getTables().size() > 1;
        return unplaced && !read.namesResult(reference.getColumn()) ? first(read.getTables(), reference) : null;
    }

    private InferredColumn first(final List<String> tables, final Reference reference) {
        final String table = usable(tables.get(0));
        if (table == null) {
            return null;
        }
        final InferredColumn column = schema.table(table).column(reference.getColumn());
        column.note("airgap: may be in " + String.join(" or ", tables.subList(1, tables.size()))
                + " instead: named without its table in a statement on them all");
        return column;
    }

    private String knownIn(final List<String> tables, final String column) {
        for (final String table : tables) {
            final InferredTable known = schema.find(table);
            if (known != null && known.has(column)) {
                return table;
            }
        }
        return null;
    }

    private String usable(final String table) {
        return table == null || made.contains(table) ? null : table;
    }
}
