package io.github.fiftieshousewife.airgap.dialects.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Builder;
import lombok.Value;

// For a dialect whose database names a constraint itself (Postgres), each constraint H2 named itself (CONSTRAINT_1A)
// on a table a statement made or changed is renamed as that database names it, once the statement has run: a primary
// key <table>_pkey, a unique constraint <table>_<columns>_key, a foreign key <table>_<columns>_fkey, cut to 63
// characters as Postgres cuts them (the longer of the table's and the columns' part first), with a number after the
// label where the name is taken. A primary key's or unique constraint's index that H2 named gets the constraint's name,
// as Postgres's has, after every statement on its table, since H2 names them afresh when it rebuilds a table.
// So a migration that later looks for, or drops, a constraint or its index by the name Postgres gave it finds it.
@SuppressFBWarnings(value = {"IMPROPER_UNICODE", "REDOS"},
        justification = "Names from the stand-in's own catalog, lower-cased in the root locale as Postgres folds"
                + " them; the pattern reads one statement the application itself sent, on the developer's own machine")
final class ConstraintNaming {

    private static final int LONGEST = 63;
    private static final Pattern MAKES = Pattern.compile(
            "(?is)^\\s*(?:CREATE\\s+(?:(?:GLOBAL|LOCAL|TEMPORARY|TEMP|UNLOGGED)\\s+)*TABLE|ALTER\\s+TABLE)"
                    + "\\s+(?:IF\\s+(?:NOT\\s+)?EXISTS\\s+)?(?:ONLY\\s+)?([\\w.\"]+)");
    private static final Pattern H2_NAMED = Pattern.compile("(?i)^constraint_[0-9a-f]+$");
    private static final Pattern H2_INDEX = Pattern.compile("(?i)^primary_key_[0-9a-f]+$|_index_[0-9a-f]+$");
    private static final String MADE = "SELECT tc.table_schema, tc.table_name, tc.constraint_name, tc.constraint_type,"
            + " tc.index_name, (SELECT LISTAGG(k.column_name, '_') WITHIN GROUP (ORDER BY k.ordinal_position)"
            + " FROM information_schema.key_column_usage k WHERE k.constraint_schema = tc.constraint_schema"
            + " AND k.constraint_name = tc.constraint_name) FROM information_schema.table_constraints tc"
            + " WHERE LOWER(tc.table_name) = ? AND tc.constraint_type IN ('PRIMARY KEY', 'UNIQUE', 'FOREIGN KEY')";
    private static final String TAKEN = "SELECT constraint_name FROM information_schema.table_constraints"
            + " WHERE constraint_schema = ? UNION SELECT index_name FROM information_schema.indexes"
            + " WHERE index_schema = ?";

    private final Lookups database;

    ConstraintNaming(final Lookups database) {
        this.database = database;
    }

    // Renames what H2 named itself on the table the statement made or changed; nothing for any other statement
    void after(final String sql) throws Exception {
        final Matcher table = MAKES.matcher(sql);
        if (!table.find()) {
            return;
        }
        final String bare = table.group(1).replace("\"", "");
        final String name = bare.substring(bare.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        for (final String[] row : database.rows(MADE, 6, name)) {
            named(MadeConstraint.builder().schema(row[0]).table(row[1]).name(row[2]).type(row[3]).index(row[4])
                    .columns(row[5]).build());
        }
    }

    // The constraint renamed if H2 named it, and a primary key's or unique constraint's index, if H2 named it (as it
    // does again when it rebuilds a table to add a column), given the constraint's name
    private void named(final MadeConstraint constraint) throws Exception {
        final String schema = quoted(constraint.getSchema());
        String name = constraint.getName();
        if (H2_NAMED.matcher(name).matches()) {
            name = free(constraint);
            database.run("ALTER TABLE " + schema + "." + quoted(constraint.getTable()) + " RENAME CONSTRAINT "
                    + quoted(constraint.getName()) + " TO " + quoted(name));
        }
        final String index = constraint.getIndex();
        if (index != null && !"FOREIGN KEY".equals(constraint.getType()) && H2_INDEX.matcher(index).find()) {
            database.run("ALTER INDEX " + schema + "." + quoted(index) + " RENAME TO " + quoted(name));
        }
    }

    // Postgres's name for the constraint, numbered after its label where the schema has the name already
    private String free(final MadeConstraint constraint) throws Exception {
        final Set<String> taken = new HashSet<>();
        final String schema = constraint.getSchema();
        database.rows(TAKEN, 1, schema, schema).forEach(row -> taken.add(row[0].toLowerCase(Locale.ROOT)));
        final String label = label(constraint.getType());
        final String columns = "PRIMARY KEY".equals(constraint.getType()) ? ""
                : constraint.getColumns().toLowerCase(Locale.ROOT);
        final String table = constraint.getTable().toLowerCase(Locale.ROOT);
        String name = objectName(table, columns, label);
        for (int pass = 1; taken.contains(name); pass++) {
            name = objectName(table, columns, label + pass);
        }
        return name;
    }

    private static String label(final String type) {
        if ("PRIMARY KEY".equals(type)) {
            return "pkey";
        }
        return "UNIQUE".equals(type) ? "key" : "fkey";
    }

    // Postgres's makeObjectName: <table>_<columns>_<label>, the longer of the first two parts cut first to fit
    private static String objectName(final String table, final String columns, final String label) {
        int tableChars = table.length();
        int columnChars = columns.length();
        final int room = LONGEST - label.length() - 1 - (columns.isEmpty() ? 0 : 1);
        while (tableChars + columnChars > room) {
            if (tableChars > columnChars) {
                tableChars--;
            } else {
                columnChars--;
            }
        }
        return table.substring(0, tableChars) + (columns.isEmpty() ? "" : "_" + columns.substring(0, columnChars))
                + "_" + label;
    }

    private static String quoted(final String name) {
        return "\"" + name.replace("\"", "\"\"") + "\"";
    }

    // A primary key, unique constraint or foreign key on a table, as H2's information_schema lists it: its index is
    // null for a constraint with none, and its columns are joined by _
    @Value
    @Builder
    static final class MadeConstraint {
        String schema;
        String table;
        String name;
        String type;
        String index;
        String columns;
    }
}
