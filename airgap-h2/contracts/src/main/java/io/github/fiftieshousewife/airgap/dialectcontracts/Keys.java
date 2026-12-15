package io.github.fiftieshousewife.airgap.dialectcontracts;

import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

// A table's foreign keys and indexes, from JDBC's metadata. A foreign key by its name, columns, the table and columns
// it references, and its rules; an index by its name, uniqueness and columns, unless it is one a key or a constraint
// made: its name is a constraint's (Postgres), or H2's for one (PRIMARY_KEY_1A, <constraint>_INDEX_8). Each line is
// begun with what it is about and its columns follow in order, so lines of one key or index are joined by name.
// RULES are JDBC's importedKey constants, by their values.
final class Keys {

    private static final String[] RULES = {"cascade", "restrict", "set null", "no action", "set default"};
    private static final Pattern H2_MADE = Pattern.compile("^primary_key_[0-9a-f]+$|_index_[0-9a-f]+$");

    private final DatabaseMetaData metadata;
    private final String schema;

    Keys(final DatabaseMetaData metadata, final String schema) {
        this.metadata = metadata;
        this.schema = schema;
    }

    List<String> foreign(final String table) throws SQLException {
        final Map<String, String> heads = new TreeMap<>();
        final Map<String, List<String>> columns = new TreeMap<>();
        final Map<String, List<String>> referenced = new TreeMap<>();
        try (ResultSet rows = metadata.getImportedKeys(null, schema, table)) {
            while (rows.next()) {
                final String name = String.valueOf(lower(rows.getString("FK_NAME")));
                heads.put(name, lower(rows.getString("PKTABLE_NAME")) + "\u0000 on update "
                        + RULES[rows.getShort("UPDATE_RULE")] + " on delete " + RULES[rows.getShort("DELETE_RULE")]);
                columns.computeIfAbsent(name, ignored -> new ArrayList<>()).add(lower(rows.getString("FKCOLUMN_NAME")));
                referenced.computeIfAbsent(name, ignored -> new ArrayList<>())
                        .add(lower(rows.getString("PKCOLUMN_NAME")));
            }
        }
        final List<String> lines = new ArrayList<>();
        heads.forEach((name, head) -> lines.add("foreign key " + table + "." + name + " (" + joined(columns.get(name))
                + ") references " + head.replace("\u0000", " (" + joined(referenced.get(name)) + ")")));
        return lines;
    }

    List<String> indexes(final String table, final Set<String> constraints) throws SQLException {
        final Map<String, String> uniqueness = new TreeMap<>();
        final Map<String, List<String>> columns = new TreeMap<>();
        try (ResultSet rows = metadata.getIndexInfo(null, schema, table, false, true)) {
            while (rows.next()) {
                final String name = lower(rows.getString("INDEX_NAME"));
                if (isItsOwn(name, constraints)) {
                    uniqueness.put(name, rows.getBoolean("NON_UNIQUE") ? "" : "unique ");
                    columns.computeIfAbsent(name, ignored -> new ArrayList<>())
                            .add(lower(rows.getString("COLUMN_NAME")));
                }
            }
        }
        final List<String> lines = new ArrayList<>();
        columns.forEach((name, each) -> lines.add("index " + table + "." + name + " " + uniqueness.get(name) + "("
                + joined(each) + ")"));
        return lines;
    }

    // Whether an index was made for itself, not by a key or a constraint
    private static boolean isItsOwn(final String name, final Set<String> constraints) {
        return name != null && !constraints.contains(name) && !H2_MADE.matcher(name).find();
    }

    private static String joined(final List<String> names) {
        return String.join(", ", names);
    }

    private static String lower(final String name) {
        return name == null ? null : name.toLowerCase(Locale.ROOT);
    }
}
