package io.github.fiftieshousewife.airgap.localstart.schemas;

import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Join;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Values;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

// What statements say of tables as a whole. A table's key: the column compared alone with a value in the WHERE clause
// of two statements or more, or, given NULL first in an INSERT by position as MySQL's auto-increment keys are, one
// named id or <table>_id, or for its first word. A key is given values by the database where an INSERT leaves it out or
// gives it NULL first. A table an INSERT gives more values by position than it has columns named gets unnamed ones.
// Columns compared with each other in two tables are joins: each takes the other's type, and, where one is a key, they
// suggest a foreign key: noted for a person, never created, since an enforced one would stop rows being written to an
// empty stand-in (Namur's heuristics; see the prior art research).
final class KeysAndJoins {

    private static final int KEY_STATEMENTS = 2;

    private final Map<String, ReadStatement> reads;
    private final Recorded recorded;
    private final Resolver resolver;

    KeysAndJoins(final Map<String, ReadStatement> reads, final Recorded recorded, final Resolver resolver) {
        this.reads = reads;
        this.recorded = recorded;
        this.resolver = resolver;
    }

    void find() {
        final Map<String, Integer> counts = new LinkedHashMap<>();
        reads.values().forEach(read -> countKey(read, counts));
        counts.entrySet().stream().filter(count -> count.getValue() >= KEY_STATEMENTS)
                .sorted((one, other) -> other.getValue() - one.getValue()).forEach(this::key);
        reads.values().forEach(this::values);
        reads.forEach((id, read) -> read.getJoins().forEach(join -> join(read, join, caller(id))));
    }

    private void countKey(final ReadStatement read, final Map<String, Integer> counts) {
        final String table = read.getSoleKey() == null ? null : resolver.tableOf(read, read.getSoleKey());
        if (table != null) {
            counts.merge(table + " " + read.getSoleKey().getColumn(), 1, Integer::sum);
        }
    }

    private void key(final Map.Entry<String, Integer> count) {
        final String[] tableAndColumn = count.getKey().split(" ");
        final InferredTable table = resolver.getSchema().table(tableAndColumn[0]);
        if (table.key() == null) {
            table.column(tableAndColumn[1]).setKey("compared alone with a value in the WHERE clause of "
                    + count.getValue() + " statements");
        }
    }

    private void values(final ReadStatement read) {
        final List<String> tables = read.getTables();
        final InferredTable table = "insert".equals(read.getKind()) && !tables.isEmpty()
                ? resolver.getSchema().find(tables.get(0)) : null;
        if (table != null) {
            leftOut(table, read.getValues());
            unnamed(table, read.getValues().getPositional());
            read.getValues().getNulls().forEach(position -> givenNull(table, position));
        }
    }

    private static void leftOut(final InferredTable table, final Values values) {
        final InferredColumn key = table.key();
        final List<String> listed = values.getColumns();
        if (key != null && !listed.isEmpty() && !listed.contains(key.getName())) {
            key.setIdentity();
        }
    }

    private static void unnamed(final InferredTable table, final int positional) {
        if (positional > 0) {
            table.note("airgap: an INSERT gives values by position, so the order of its columns matters, and it is a"
                    + " guess: its key first, then the order the application read them in; check it");
        }
        for (int position = table.getColumns().size(); position < positional; position++) {
            table.column("unnamed_" + (position + 1)).note("airgap: a value an INSERT gives by position, whose"
                    + " column no statement names: name it");
        }
    }

    // A value given NULL by position: the key, given first, is one the database gives values to
    private static void givenNull(final InferredTable table, final int position) {
        if (position != 0) {
            return;
        }
        if (table.key() == null) {
            namedAsKey(table);
        }
        if (table.key() != null) {
            table.key().setIdentity();
        }
    }

    // With no key found, the column named id or <table>_id (book_id for books or book_info), given NULL first as a key
    private static void namedAsKey(final InferredTable table) {
        final String name = table.getName().substring(table.getName().lastIndexOf('.') + 1);
        final String singular = name.endsWith("s") ? name.substring(0, name.length() - 1) : name;
        Stream.of("id", name + "_id", singular + "_id", name.split("_")[0] + "_id").filter(table::has).findFirst()
                .ifPresent(key -> table.column(key).setKey("given NULL first in an INSERT by position, as an"
                        + " auto-increment key is"));
        if (table.key() == null) {
            table.note("airgap: an INSERT gives NULL first by position, as for an auto-increment key: which"
                    + " column is it?");
        }
    }

    private void join(final ReadStatement read, final Join join, final String caller) {
        final String left = resolver.tableOf(read, join.getLeft());
        final String right = resolver.tableOf(read, join.getRight());
        if (left != null && right != null && !left.equals(right)) {
            joined(left + "." + join.getLeft().getColumn(), right + "." + join.getRight().getColumn(), caller);
            InferredColumn.joined(resolver.column(read, join.getLeft()), resolver.column(read, join.getRight()));
        }
    }

    private void joined(final String left, final String right, final String caller) {
        if (isKey(right)) {
            resolver.getSchema().note(foreignKey(left, right, caller));
        } else if (isKey(left)) {
            resolver.getSchema().note(foreignKey(right, left, caller));
        } else {
            resolver.getSchema().note("airgap: joined, so perhaps a foreign key: " + left + " = " + right + " (a join"
                    + " sent by " + caller + ")");
        }
    }

    private static String foreignKey(final String from, final String to, final String caller) {
        return "airgap: foreign key not created: " + from + " -> " + to + " (a join sent by " + caller + ")";
    }

    private boolean isKey(final String tableAndColumn) {
        final int dot = tableAndColumn.lastIndexOf('.');
        final InferredTable table = resolver.getSchema().find(tableAndColumn.substring(0, dot));
        final String column = tableAndColumn.substring(dot + 1);
        return table != null && table.has(column) && table.column(column).getKey() != null;
    }

    private String caller(final String id) {
        return recorded.getStatements().get(id).getCaller();
    }
}
